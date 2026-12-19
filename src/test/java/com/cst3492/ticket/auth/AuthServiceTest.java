package com.cst3492.ticket.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository users;

    @Mock
    private PasswordHasher passwordHasher;

    @InjectMocks
    private AuthService authService;

    @Test
    void authenticatesWithMatchingPassword() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(7L);
        when(user.getUsername()).thenReturn("employee");
        when(user.getDisplayName()).thenReturn("Demo Employee");
        when(user.getRole()).thenReturn(Role.EMPLOYEE);
        when(user.getPasswordHash()).thenReturn("stored-hash");
        when(users.findByUsername("employee")).thenReturn(Optional.of(user));
        when(passwordHasher.verify("secret", "stored-hash")).thenReturn(true);

        Optional<SessionUser> result = authService.authenticate(" employee ", "secret");

        assertTrue(result.isPresent());
        assertEquals(new SessionUser(7L, "employee", "Demo Employee", Role.EMPLOYEE), result.get());
        verify(passwordHasher).verify("secret", "stored-hash");
    }

    @Test
    void rejectsWrongPassword() {
        User user = mock(User.class);
        when(user.getPasswordHash()).thenReturn("stored-hash");
        when(users.findByUsername("employee")).thenReturn(Optional.of(user));
        when(passwordHasher.verify("wrong", "stored-hash")).thenReturn(false);

        assertTrue(authService.authenticate("employee", "wrong").isEmpty());
    }

    @Test
    void rejectsMissingCredentialsWithoutDatabaseAccess() {
        assertTrue(authService.authenticate(null, null).isEmpty());
        verifyNoInteractions(users, passwordHasher);
    }
}
