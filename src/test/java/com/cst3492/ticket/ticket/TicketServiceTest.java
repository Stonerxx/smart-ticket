package com.cst3492.ticket.ticket;

import com.cst3492.ticket.ai.AiAssessment;
import com.cst3492.ticket.ai.AiAssessmentService;
import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.auth.UserView;
import com.cst3492.ticket.ticket.event.TicketDecidedEvent;
import com.cst3492.ticket.ticket.event.TicketSubmittedEvent;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TicketServiceTest {

    private static final SessionUser EMPLOYEE =
            new SessionUser(1L, "employee", "Demo Employee", Role.EMPLOYEE);
    private static final SessionUser ADMIN =
            new SessionUser(3L, "admin", "Demo Admin", Role.ADMIN);

    @Mock
    private TicketTransactionalService transactionalService;

    @Mock
    private Instance<AiAssessmentService> aiServices;

    @Mock
    private Event<TicketSubmittedEvent> submittedEvents;

    @Mock
    private Event<TicketDecidedEvent> decidedEvents;

    @InjectMocks
    private TicketService ticketService;

    @Test
    void usesFallbackWhenNoAiImplementationIsInstalled() {
        when(aiServices.isUnsatisfied()).thenReturn(true);
        when(transactionalService.create(eq(EMPLOYEE), any(), any()))
                .thenReturn(ticketDetail(AiMode.FALLBACK));
        stubSubmittedEvent();

        TicketDetail result = ticketService.create(EMPLOYEE,
                new TicketCreateRequest("VPN access", "Cannot connect."));

        ArgumentCaptor<AiAssessment> assessment = ArgumentCaptor.forClass(AiAssessment.class);
        verify(transactionalService).create(eq(EMPLOYEE), any(), assessment.capture());
        assertEquals(AiMode.FALLBACK, assessment.getValue().aiMode());
        assertNull(assessment.getValue().summary());
        verify(submittedEvents).fireAsync(any(TicketSubmittedEvent.class));
        assertEquals(AiMode.FALLBACK, result.getAiMode());
    }

    @Test
    void passesSuccessfulAiAssessmentToTransactionalService() {
        AiAssessmentService aiService = mock(AiAssessmentService.class);
        AiAssessment assessment = new AiAssessment(Category.IT_SUPPORT, Priority.MEDIUM,
                RiskLevel.LOW, "VPN connection issue", "Reset the VPN profile.", AiMode.LLM, "test-model");
        when(aiServices.isUnsatisfied()).thenReturn(false);
        when(aiServices.get()).thenReturn(aiService);
        when(aiService.assess("VPN access", "Cannot connect.")).thenReturn(assessment);
        when(transactionalService.create(eq(EMPLOYEE), any(), any()))
                .thenReturn(ticketDetail(AiMode.LLM));
        stubSubmittedEvent();

        ticketService.create(EMPLOYEE, new TicketCreateRequest("VPN access", "Cannot connect."));

        ArgumentCaptor<AiAssessment> captured = ArgumentCaptor.forClass(AiAssessment.class);
        verify(transactionalService).create(eq(EMPLOYEE), any(), captured.capture());
        assertEquals(assessment, captured.getValue());
    }

    @Test
    void usesFallbackWhenAiImplementationThrows() {
        AiAssessmentService aiService = mock(AiAssessmentService.class);
        when(aiServices.isUnsatisfied()).thenReturn(false);
        when(aiServices.get()).thenReturn(aiService);
        when(aiService.assess(any(), any())).thenThrow(new IllegalStateException("provider unavailable"));
        when(transactionalService.create(eq(EMPLOYEE), any(), any()))
                .thenReturn(ticketDetail(AiMode.FALLBACK));
        stubSubmittedEvent();

        ticketService.create(EMPLOYEE, new TicketCreateRequest("VPN access", "Cannot connect."));

        ArgumentCaptor<AiAssessment> captured = ArgumentCaptor.forClass(AiAssessment.class);
        verify(transactionalService).create(eq(EMPLOYEE), any(), captured.capture());
        assertEquals(AiMode.FALLBACK, captured.getValue().aiMode());
    }

    @Test
    void publishesDecisionEventAfterTransactionalDecision() {
        TicketDecisionRequest request = new TicketDecisionRequest(Decision.APPROVE, "Approved.");
        when(transactionalService.decide(eq(ADMIN), eq(42L), eq(request)))
                .thenReturn(ticketDetail(AiMode.FALLBACK));
        when(decidedEvents.fireAsync(any())).thenReturn(completedStage());

        ticketService.decide(ADMIN, 42L, request);

        ArgumentCaptor<TicketDecidedEvent> event = ArgumentCaptor.forClass(TicketDecidedEvent.class);
        verify(decidedEvents).fireAsync(event.capture());
        assertEquals(42L, event.getValue().ticketId());
        assertEquals(ADMIN.id(), event.getValue().actorId());
        assertEquals(EMPLOYEE.id(), event.getValue().submitterId());
        assertEquals(Decision.APPROVE, event.getValue().decision());
    }

    private void stubSubmittedEvent() {
        when(submittedEvents.fireAsync(any())).thenReturn(completedStage());
    }

    private static <T> CompletionStage<T> completedStage() {
        return CompletableFuture.completedFuture(null);
    }

    private static TicketDetail ticketDetail(AiMode aiMode) {
        TicketDetail detail = new TicketDetail();
        detail.setId(42L);
        detail.setTitle("VPN access");
        detail.setAiMode(aiMode);
        detail.setSubmittedBy(UserView.from(EMPLOYEE));
        return detail;
    }
}
