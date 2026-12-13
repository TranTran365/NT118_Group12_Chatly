package com.group12.chatly.ui.auth;

import android.content.Context;
import android.content.res.Resources;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class GoogleSignInConfigTest {
    private Context context;
    private Resources resources;

    @Before
    public void setUp() {
        context = mock(Context.class);
        resources = mock(Resources.class);
        when(context.getResources()).thenReturn(resources);
        when(context.getPackageName()).thenReturn("com.group12.chatly");
    }

    @Test
    public void missingClientIdReturnsNull() {
        assertNull(GoogleSignInConfig.getWebClientId(context));
    }

    @Test
    public void blankClientIdReturnsNull() {
        when(resources.getIdentifier("default_web_client_id", "string", "com.group12.chatly"))
                .thenReturn(123);
        when(resources.getString(123)).thenReturn("  ");
        assertNull(GoogleSignInConfig.getWebClientId(context));
    }

    @Test
    public void generatedClientIdIsUsed() {
        when(resources.getIdentifier("default_web_client_id", "string", "com.group12.chatly"))
                .thenReturn(123);
        when(resources.getString(123)).thenReturn("  example.apps.googleusercontent.com  ");
        assertEquals("example.apps.googleusercontent.com", GoogleSignInConfig.getWebClientId(context));
    }
}
