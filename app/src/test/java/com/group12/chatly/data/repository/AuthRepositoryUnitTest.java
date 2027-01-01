package com.group12.chatly.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group12.chatly.data.model.User;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class AuthRepositoryUnitTest {

    @Mock
    private FirebaseAuth mockAuth;

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private FirebaseUser mockUser;

    @Mock
    private Task<Void> mockVoidTask;

    private AuthRepository authRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        authRepository = new AuthRepository(mockAuth, mockFirestore);
    }

    @Test
    public void testIsUserLoggedIn_whenUserExists_returnsTrue() {
        when(mockAuth.getCurrentUser()).thenReturn(mockUser);

        assertTrue(authRepository.isUserLoggedIn());
    }

    @Test
    public void testIsUserLoggedIn_whenNoUser_returnsFalse() {
        when(mockAuth.getCurrentUser()).thenReturn(null);

        assertFalse(authRepository.isUserLoggedIn());
    }

    @Test
    public void testGetCurrentUserId_whenLoggedIn_returnsUid() {
        when(mockAuth.getCurrentUser()).thenReturn(mockUser);
        when(mockUser.getUid()).thenReturn("user_abc_123");

        assertEquals("user_abc_123", authRepository.getCurrentUserId());
    }

    @Test
    public void testGetCurrentUserId_whenLoggedOut_returnsNull() {
        when(mockAuth.getCurrentUser()).thenReturn(null);

        assertNull(authRepository.getCurrentUserId());
    }

    @Test
    public void testLogout_invokesFirebaseAuthSignOut() {
        authRepository.logout();

        verify(mockAuth).signOut();
    }

    @Test
    public void testGetCurrentUserProfile_whenNoUser_callsOnFailure() {
        when(mockAuth.getCurrentUser()).thenReturn(null);

        final boolean[] failureCalled = {false};
        authRepository.getCurrentUserProfile(new AuthCallback<User>() {
            @Override
            public void onSuccess(User result) {
            }

            @Override
            public void onFailure(String errorMessage) {
                failureCalled[0] = true;
                assertEquals("No user is currently authenticated.", errorMessage);
            }
        });

        assertTrue(failureCalled[0]);
    }

    @Test
    public void testSendPasswordResetEmail_whenEmailEmpty_callsOnFailure() {
        final boolean[] failureCalled = {false};
        authRepository.sendPasswordResetEmail("", new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onFailure(String errorMessage) {
                failureCalled[0] = true;
                assertEquals("Email cannot be empty.", errorMessage);
            }
        });

        assertTrue(failureCalled[0]);
    }

    @Test
    public void testUpdateFcmToken_whenNotLoggedIn_callsOnFailure() {
        when(mockAuth.getCurrentUser()).thenReturn(null);

        final boolean[] failureCalled = {false};
        authRepository.updateFcmToken("sample_token", new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onFailure(String errorMessage) {
                failureCalled[0] = true;
                assertEquals("User is not authenticated.", errorMessage);
            }
        });

        assertTrue(failureCalled[0]);
    }

    @Test
    public void testUpdatePhoneNumber_whenNotLoggedIn_callsOnFailure() {
        when(mockAuth.getCurrentUser()).thenReturn(null);

        final boolean[] failureCalled = {false};
        authRepository.updatePhoneNumber("+84912345678", new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { }
            @Override public void onFailure(String errorMessage) {
                failureCalled[0] = true;
                assertEquals("No user is currently authenticated.", errorMessage);
            }
        });

        assertTrue(failureCalled[0]);
    }

    @Test
    public void testRequestEmailUpdate_whenEmptyEmail_callsOnFailure() {
        when(mockAuth.getCurrentUser()).thenReturn(mockUser);

        final boolean[] failureCalled = {false};
        authRepository.requestEmailUpdate("  ", new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { }
            @Override public void onFailure(String errorMessage) {
                failureCalled[0] = true;
                assertEquals("Email cannot be empty.", errorMessage);
            }
        });

        assertTrue(failureCalled[0]);
    }

    @Test
    public void testRemoveAvatar_whenNotLoggedIn_callsOnFailure() {
        when(mockAuth.getCurrentUser()).thenReturn(null);

        final boolean[] failureCalled = {false};
        authRepository.removeAvatar(new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { }
            @Override public void onFailure(String errorMessage) {
                failureCalled[0] = true;
                assertEquals("No authenticated user.", errorMessage);
            }
        });

        assertTrue(failureCalled[0]);
    }
}
