package com.cst3492.ticket.ticket;

import com.cst3492.ticket.ai.AiAssessment;
import com.cst3492.ticket.ai.AiAssessmentService;
import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.auth.UserView;
import com.cst3492.ticket.common.ApiException;
import com.cst3492.ticket.ticket.event.TicketDecidedEvent;
import com.cst3492.ticket.ticket.event.TicketSubmittedEvent;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Instance;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
    void rejectsNonEmployeeBeforeCallingAiOrPublishing() {
        TicketCreateRequest request = new TicketCreateRequest("VPN access", "Cannot connect.");

        ApiException exception = assertThrows(ApiException.class,
                () -> ticketService.create(ADMIN, request));

        assertEquals(Response.Status.FORBIDDEN, exception.getStatus());
        verifyNoInteractions(aiServices, transactionalService, submittedEvents, decidedEvents);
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
    void doesNotLogRawProviderExceptionDetails() {
        AiAssessmentService aiService = mock(AiAssessmentService.class);
        when(aiServices.isUnsatisfied()).thenReturn(false);
        when(aiServices.get()).thenReturn(aiService);
        when(aiService.assess(any(), any()))
                .thenThrow(new IllegalStateException("provider-secret-token"));
        when(transactionalService.create(eq(EMPLOYEE), any(), any()))
                .thenReturn(ticketDetail(AiMode.FALLBACK));
        stubSubmittedEvent();

        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(TicketService.class.getName());
        Level previousLevel = logger.getLevel();
        logger.setLevel(Level.ALL);
        logger.addHandler(handler);
        try {
            ticketService.create(EMPLOYEE, new TicketCreateRequest("VPN access", "Cannot connect."));
        } finally {
            logger.removeHandler(handler);
            logger.setLevel(previousLevel);
        }

        assertTrue(records.stream().noneMatch(record ->
                String.valueOf(record.getMessage()).contains("provider-secret-token")));
        assertTrue(records.stream().allMatch(record -> record.getThrown() == null));
    }

    @ParameterizedTest
    @EnumSource(value = AiMode.class, names = {"LLM", "MOCK"})
    void fallsBackWhenAssessmentForAiModeIsIncomplete(AiMode mode) {
        AiAssessmentService aiService = mock(AiAssessmentService.class);
        AiAssessment incomplete = new AiAssessment(null, null, null, " ", "", mode, "test-model");
        when(aiServices.isUnsatisfied()).thenReturn(false);
        when(aiServices.get()).thenReturn(aiService);
        when(aiService.assess("VPN access", "Cannot connect.")).thenReturn(incomplete);
        when(transactionalService.create(eq(EMPLOYEE), any(), any()))
                .thenReturn(ticketDetail(AiMode.FALLBACK));
        stubSubmittedEvent();

        ticketService.create(EMPLOYEE, new TicketCreateRequest("VPN access", "Cannot connect."));

        ArgumentCaptor<AiAssessment> captured = ArgumentCaptor.forClass(AiAssessment.class);
        verify(transactionalService).create(eq(EMPLOYEE), any(), captured.capture());
        assertEquals(AiMode.FALLBACK, captured.getValue().aiMode());
        assertNull(captured.getValue().category());
        assertNull(captured.getValue().priority());
        assertNull(captured.getValue().riskLevel());
        assertNull(captured.getValue().summary());
        assertNull(captured.getValue().suggestion());
        ArgumentCaptor<TicketSubmittedEvent> event = ArgumentCaptor.forClass(TicketSubmittedEvent.class);
        verify(submittedEvents).fireAsync(event.capture());
        assertEquals(AiMode.FALLBACK, event.getValue().aiMode());
    }

    @Test
    void publishesDecisionEventAfterTransactionalDecision() {
        TicketDecisionRequest request = new TicketDecisionRequest(Decision.APPROVE, "Approved.");
        when(transactionalService.decide(eq(ADMIN), eq(42L), eq(request)))
                .thenReturn(decidedTicketDetail("Approved.", "2026-12-18T12:00:00Z"));
        when(decidedEvents.fireAsync(any())).thenReturn(completedStage());

        ticketService.decide(ADMIN, 42L, request);

        ArgumentCaptor<TicketDecidedEvent> event = ArgumentCaptor.forClass(TicketDecidedEvent.class);
        verify(decidedEvents).fireAsync(event.capture());
        assertEquals(42L, event.getValue().ticketId());
        assertEquals(ADMIN.id(), event.getValue().actorId());
        assertEquals(EMPLOYEE.id(), event.getValue().submitterId());
        assertEquals(Decision.APPROVE, event.getValue().decision());
        assertEquals("Approved.", event.getValue().comment());
        assertEquals(Instant.parse("2026-12-18T12:00:00Z"), event.getValue().decidedAt());
    }

    @Test
    void usesPersistedApprovalDataForDecisionEvent() {
        TicketDecisionRequest request = new TicketDecisionRequest(Decision.APPROVE, "   ");
        when(transactionalService.decide(eq(ADMIN), eq(42L), eq(request)))
                .thenReturn(decidedTicketDetail(null, "2026-12-18T12:00:00Z"));
        when(decidedEvents.fireAsync(any())).thenReturn(completedStage());

        ticketService.decide(ADMIN, 42L, request);

        ArgumentCaptor<TicketDecidedEvent> event = ArgumentCaptor.forClass(TicketDecidedEvent.class);
        verify(decidedEvents).fireAsync(event.capture());
        assertNull(event.getValue().comment());
        assertEquals(Instant.parse("2026-12-18T12:00:00Z"), event.getValue().decidedAt());
    }

    @Test
    void failedAsyncObserverDoesNotChangeCommittedResult() {
        when(aiServices.isUnsatisfied()).thenReturn(true);
        TicketDetail committed = ticketDetail(AiMode.FALLBACK);
        when(transactionalService.create(eq(EMPLOYEE), any(), any())).thenReturn(committed);
        when(submittedEvents.fireAsync(any())).thenReturn(
                CompletableFuture.failedFuture(new IllegalStateException("simulated observer failure")));

        assertEquals(committed, ticketService.create(EMPLOYEE, new TicketCreateRequest("VPN", "Demo")));
        verify(submittedEvents).fireAsync(any(TicketSubmittedEvent.class));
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

    private static TicketDetail decidedTicketDetail(String comment, String createdAt) {
        TicketDetail detail = ticketDetail(AiMode.FALLBACK);
        detail.setStatus(TicketStatus.APPROVED);
        ApprovalView approval = new ApprovalView();
        approval.setDecision(Decision.APPROVE);
        approval.setComment(comment);
        approval.setReviewer(UserView.from(ADMIN));
        approval.setCreatedAt(createdAt);
        detail.setApproval(approval);
        return detail;
    }
}
