package com.homehost.nerdsonly.jarvis;

import com.homehost.nerdsonly.status.DeviceStatusSnapshot;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Contract tests for the local J.A.R.V.I.S. personality and command router. */
public final class JarvisPersonaTest {
    private final JarvisPersona persona = new JarvisPersona();
    private final DeviceStatusSnapshot unavailable = DeviceStatusSnapshot.unavailable(
            "test-device", "No authenticated inventory source is installed.");

    @Test
    public void returnsComposedWelcomeAndGreeting() {
        String welcome = persona.welcomeBack(unavailable);
        assertTrue(welcome.contains("sir"));
        assertTrue(welcome.contains("console is ready"));
        assertTrue(welcome.contains("inventory has not been verified"));

        JarvisPersona.Reply reply = persona.answer("hello Jarvis", unavailable, false);
        assertNull(reply.route);
        assertEquals(JarvisHologramView.Mode.CONFIRMING, reply.mode);
        assertTrue(reply.spoken.contains("sir"));
    }

    @Test
    public void routesOnlyRecognisedProtectedWorkspaces() {
        JarvisPersona.Reply nodes = persona.answer("open nodes", unavailable, false);
        assertEquals("NODES", nodes.route);

        JarvisPersona.Reply systems = persona.answer("navigate to system diagnostics", unavailable, false);
        assertEquals("SYSTEMS", systems.route);

        JarvisPersona.Reply unknown = persona.answer("open the moon", unavailable, false);
        assertNull(unknown.route);
        assertTrue(unknown.text.contains("could not identify that workspace"));
    }

    @Test
    public void doesNotMistakeTheWordWhichForAHiGreeting() {
        JarvisPersona.Reply reply = persona.answer("which devices?", unavailable, false);
        assertFalse(reply.text.startsWith("Good morning"));
        assertTrue(reply.text.contains("device inventory"));
    }

    @Test
    public void reportsMissingTelemetryInsteadOfInventingIt() {
        JarvisPersona.Reply status = persona.answer("system status", unavailable, false);
        assertEquals(JarvisHologramView.Mode.ALERT, status.mode);
        assertTrue(status.text.contains("cannot verify the fleet"));
        assertTrue(status.text.contains("unavailable"));

        JarvisPersona.Reply battery = persona.answer("battery report", unavailable, false);
        assertTrue(battery.text.contains("battery readings"));
    }

    @Test
    public void explainsPushToTalkPrivacyAccurately() {
        JarvisPersona.Reply reply = persona.answer("are you always listening", unavailable, false);
        assertTrue(reply.text.contains("microphone is inactive"));
        assertTrue(reply.text.contains("no background wake-word listener"));
    }

    @Test
    public void keepsCapabilityClaimsWithinTheConnectedBuild() {
        JarvisPersona.Reply reply = persona.answer("what can you do", unavailable, false);
        assertTrue(reply.text.contains("General conversation"));
        assertTrue(reply.text.contains("remote-control actions are not connected"));
    }

    @Test
    public void offersACharacterfulButBoundedFallback() {
        JarvisPersona.Reply reply = persona.answer("rearrange the planets", unavailable, false);
        assertNull(reply.route);
        assertTrue(reply.text.contains("I shall not pretend"));
        assertNotNull(reply.mode);
    }
}
