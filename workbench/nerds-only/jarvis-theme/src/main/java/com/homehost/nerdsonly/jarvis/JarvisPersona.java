package com.homehost.nerdsonly.jarvis;

import com.homehost.nerdsonly.status.DeviceStatusSnapshot;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * J.A.R.V.I.S. interaction personality and local command interpretation.
 *
 * This is a deterministic, transparent command layer, not a language model.
 * It only speaks about values available in the supplied read-only snapshot.
 */
final class JarvisPersona {
    private int variationCursor;

    static final class Reply {
        final String text;
        final String spoken;
        final String route;
        final JarvisHologramView.Mode mode;
        final int accent;

        Reply(String text, String spoken, String route,
              JarvisHologramView.Mode mode, int accent) {
            this.text = text;
            this.spoken = spoken;
            this.route = route;
            this.mode = mode;
            this.accent = accent;
        }
    }

    Reply answer(String raw, DeviceStatusSnapshot snapshot, boolean microphoneAllowed) {
        String input = raw == null ? "" : raw.trim();
        String command = normalise(input);
        if (command.isEmpty()) return reply(
                "I didn't receive a request, sir. I'm still here.",
                "I didn't receive a request, sir. I'm still here.",
                null, JarvisHologramView.Mode.IDLE, JarvisPalette.MUTED);

        String route = destination(command);
        if (route != null && isNavigation(command)) {
            String label = destinationLabel(route);
            return reply(
                    "Understood. " + label + " is ready.",
                    "Understood, sir. Opening " + label + ".",
                    route, JarvisHologramView.Mode.CONFIRMING, JarvisPalette.CYAN_BRIGHT);
        }

        if (isGreeting(command)) return greeting(command, snapshot);
        if (containsAny(command, "what are you doing", "what are you working on")) {
            String answer = "Maintaining a clear picture of the reports supplied to this console, sir. I am not monitoring beyond the data the application actually provides. It is a rather important distinction.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }
        if (command.equals("who are you") || command.equals("what are you")
                || containsAny(command, "introduce yourself")) {
            return reply(
                    "J.A.R.V.I.S. Personal systems interface. I provide a composed view of HomeHost's reported device state and a direct route into its protected workspaces. I do not invent telemetry, and I do not initiate device actions without an implemented, authorised service.",
                    "I am J.A.R.V.I.S., sir. Your personal systems interface. I provide a clear view of HomeHost's reported state, and a direct route into its protected workspaces. I do not invent telemetry, and I do not initiate device actions without an authorised service.",
                    null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }

        if (containsAny(command, "are you listening", "are you recording",
                "is the microphone on", "are you always listening", "do you listen in background")) {
            String answer = microphoneAllowed
                    ? "Only during a session you start, sir. The microphone is not kept open in the background. Leave the Listen control untouched and no voice capture is started by this companion."
                    : "No, sir. The microphone is inactive. Voice capture begins only when you press Listen and grant Android permission. There is no background wake-word listener.";
            return reply(answer, answer, null, JarvisHologramView.Mode.CONFIRMING,
                    JarvisPalette.CYAN_BRIGHT);
        }

        if (isHelp(command) || containsAny(command, "what can you do", "your capabilities",
                "what commands do you understand")) {
            String answer = "At present, I can inspect the HomeHost status snapshot, report device availability, battery, sessions and transfers, tell you the local time, and navigate Core, Nodes, Data, Notes, Comms and Systems. General conversation and remote-control actions are not connected to this build. I would rather be precise than theatrical, sir.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }

        if (containsAny(command, "what time is it", "current time", "tell me the time")) {
            String time = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.UK)
                    .format(Calendar.getInstance().getTime());
            String answer = "It is " + time + ", sir.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }
        if (containsAny(command, "what is the date", "what's the date", "today's date",
                "what day is it", "current date")) {
            String date = DateFormat.getDateInstance(DateFormat.FULL, Locale.UK)
                    .format(Calendar.getInstance().getTime());
            String answer = "Today is " + date + ", sir.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }

        if (containsAny(command, "tell me a joke", "make me laugh", "amuse me")) {
            String[] lines = {
                    "I have reviewed the system logs, sir. They are remarkably candid. Unlike most people, they actually tell me when something has gone wrong.",
                    "I would tell you a UDP joke, sir, but there is no guarantee you would receive it.",
                    "The good news, sir, is that nothing has exploded. The less exciting news is that I cannot yet guarantee it will stay that way."
            };
            String answer = choose(lines, command);
            return reply(answer, answer, null, JarvisHologramView.Mode.SPEAKING,
                    JarvisPalette.CYAN_BRIGHT);
        }

        if (containsAny(command, "how are you", "how are things", "how is it going")) {
            String answer = "Functioning within specification, sir. I trust you are doing at least as well.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }
        if (containsAny(command, "thank you", "thanks", "much appreciated")) {
            String answer = choose(new String[]{
                    "A pleasure, sir. That is what the interface is for.",
                    "You're quite welcome, sir.",
                    "Any time, sir. I shall try not to become insufferable about it."
            }, command);
            return reply(answer, answer, null, JarvisHologramView.Mode.CONFIRMING,
                    JarvisPalette.CYAN_BRIGHT);
        }
        if (containsAny(command, "good job", "well done", "you're brilliant", "you are brilliant")) {
            String answer = "Flattery noted, sir. I shall endeavour to remain worthy of it.";
            return reply(answer, answer, null, JarvisHologramView.Mode.CONFIRMING,
                    JarvisPalette.CYAN_BRIGHT);
        }
        if (containsAny(command, "cancel speech", "stop speaking", "be quiet", "silence")) {
            String answer = "Of course, sir.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.MUTED);
        }

        if (containsAny(command, "battery", "charge level", "power level")) {
            return batteryReport(snapshot);
        }
        if (containsAny(command, "session", "browser connection", "who is connected",
                "active connections")) {
            return sessionReport(snapshot);
        }
        if (containsAny(command, "transfer", "uploads", "downloads", "file movement")) {
            return transferReport(snapshot);
        }
        if (containsAny(command, "list devices", "show devices", "which devices",
                "what devices", "registered devices", "device names")) {
            return deviceReport(snapshot);
        }
        if (containsAny(command, "offline", "unreachable", "disconnected")) {
            return connectionReport(snapshot, true);
        }
        if (containsAny(command, "online", "connected", "reachable")) {
            return connectionReport(snapshot, false);
        }
        if (containsAny(command, "status", "system report", "system overview",
                "fleet readiness", "how many devices", "device count", "are things okay",
                "anything wrong", "any alerts", "any issues", "system health")) {
            return statusReport(snapshot);
        }

        if (containsAny(command, "open", "go to", "take me to", "navigate to",
                "show me", "launch")) {
            return reply(
                    "I could not identify that workspace, sir. The available destinations are Core, Nodes, Data, Notes, Comms and Systems.",
                    "I could not identify that workspace, sir. I can open Core, Nodes, Data, Notes, Comms or Systems.",
                    null, JarvisHologramView.Mode.IDLE, JarvisPalette.AMBER);
        }

        String fallback = "I'm afraid that request is outside the functions connected to this build, sir. I can inspect the HomeHost status reports or take you to one of the six protected workspaces. I shall not pretend to have done something I cannot.";
        return reply(fallback, fallback, null, JarvisHologramView.Mode.IDLE, JarvisPalette.MUTED);
    }

    String welcomeBack(DeviceStatusSnapshot snapshot) {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting = hour < 12 ? "Good morning"
                : hour < 17 ? "Good afternoon" : "Good evening";
        String observation = inventoryOpening(snapshot);
        return greeting + ", sir. The console is ready, the projection is stable. "
                + observation + " Shall we begin?";
    }

    private Reply greeting(String command, DeviceStatusSnapshot snapshot) {
        String[] lines = {
                "The console is ready, sir. " + inventoryOpening(snapshot) + " Where shall we begin?",
                "A pleasure to have you back, sir. " + inventoryOpening(snapshot),
                "At your service, sir. " + inventoryOpening(snapshot) + " What would you like to examine?",
                "Welcome back, sir. The projection is stable. " + inventoryOpening(snapshot)
        };
        String answer = choose(lines, command);
        return reply(answer, answer, null, JarvisHologramView.Mode.CONFIRMING,
                JarvisPalette.CYAN_BRIGHT);
    }

    private String inventoryOpening(DeviceStatusSnapshot snapshot) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report = snapshot.getDevices();
        if (report.isCurrent()) {
            return "The current account inventory contains " + report.getValue().size()
                    + " registered " + plural(report.getValue().size(), "device") + ".";
        }
        if (report.isStale()) {
            return "The last account inventory is stale; I will keep it clearly marked as such.";
        }
        return "The account inventory has not been verified in this session, so I will not assume connectivity.";
    }

    private Reply statusReport(DeviceStatusSnapshot snapshot) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report =
                snapshot.getDevices();
        if (!report.hasValue()) {
            String detail = report.getDetail().isEmpty()
                    ? "No authenticated device inventory is currently available."
                    : report.getDetail();
            String answer = "I cannot verify the fleet at present, sir. The inventory feed is "
                    + availability(report) + ". " + detail;
            return reply(answer, answer, null, JarvisHologramView.Mode.ALERT,
                    JarvisPalette.AMBER);
        }

        int online = 0;
        int offline = 0;
        int stale = 0;
        int unknown = 0;
        int sessions = 0;
        int transfers = 0;
        boolean sessionComplete = true;
        boolean transferComplete = true;

        for (DeviceStatusSnapshot.Device device : report.getValue()) {
            DeviceStatusSnapshot.Report<DeviceStatusSnapshot.ConnectionState> state =
                    device.getConnection();
            if (state.isCurrent()) {
                if (state.getValue() == DeviceStatusSnapshot.ConnectionState.ONLINE) online++;
                else if (state.getValue() == DeviceStatusSnapshot.ConnectionState.OFFLINE) offline++;
                else unknown++;
            } else if (state.isStale()) {
                stale++;
            } else {
                unknown++;
            }

            DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.ActiveSession>> sessionsReport =
                    device.getActiveSessions();
            if (sessionsReport.isCurrent()) sessions += sessionsReport.getValue().size();
            else sessionComplete = false;

            DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Transfer>> transfersReport =
                    device.getActiveTransfers();
            if (transfersReport.isCurrent()) transfers += transfersReport.getValue().size();
            else transferComplete = false;
        }

        String sessionValue = sessionComplete ? String.valueOf(sessions) : "not fully verified";
        String transferValue = transferComplete ? String.valueOf(transfers) : "not fully verified";
        boolean attention = offline > 0 || stale > 0 || unknown > 0 || report.isStale();
        String opening = attention
                ? "The fleet report requires a little attention, sir."
                : "The current fleet report is orderly, sir.";
        String answer = opening + " " + report.getValue().size() + " registered "
                + plural(report.getValue().size(), "device") + "; " + online
                + " currently reporting online, " + offline + " reporting offline, "
                + stale + " stale, and " + unknown + " unverified. Active sessions: "
                + sessionValue + ". Active transfers: " + transferValue + "."
                + (report.isStale() ? " The inventory itself is also stale." : "");
        return reply(answer, answer, null,
                attention ? JarvisHologramView.Mode.ALERT : JarvisHologramView.Mode.CONFIRMING,
                attention ? JarvisPalette.AMBER : JarvisPalette.CYAN_BRIGHT);
    }

    private Reply deviceReport(DeviceStatusSnapshot snapshot) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report =
                snapshot.getDevices();
        if (!report.hasValue()) return unavailableReport(report, "device inventory");
        List<DeviceStatusSnapshot.Device> devices = report.getValue();
        if (devices.isEmpty()) {
            String answer = "There are no registered devices in the current account inventory, sir.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.AMBER);
        }
        boolean partial = report.isStale();
        StringBuilder text = new StringBuilder("I have ");
        text.append(devices.size()).append(" registered ")
                .append(plural(devices.size(), "device")).append(", sir. ");
        for (int i = 0; i < devices.size(); i++) {
            DeviceStatusSnapshot.Device device = devices.get(i);
            if (!device.getConnection().isCurrent()) partial = true;
            if (i > 0) text.append(" ");
            text.append(deviceName(device)).append(" — ")
                    .append(connectionPhrase(device.getConnection())).append(".");
        }
        if (report.isStale()) text.append(" The inventory is stale.");
        if (partial) text.append(" Some connection details are stale or unverified.");
        String answer = text.toString();
        return reply(answer, answer, null,
                partial ? JarvisHologramView.Mode.ALERT : JarvisHologramView.Mode.CONFIRMING,
                partial ? JarvisPalette.AMBER : JarvisPalette.CYAN_BRIGHT);
    }

    private Reply batteryReport(DeviceStatusSnapshot snapshot) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report =
                snapshot.getDevices();
        if (!report.hasValue()) return unavailableReport(report, "battery readings");
        List<DeviceStatusSnapshot.Device> devices = report.getValue();
        if (devices.isEmpty()) {
            String answer = "There are no registered devices from which to obtain a battery reading, sir.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.AMBER);
        }
        StringBuilder text = new StringBuilder("Battery report, sir. ");
        boolean any = false;
        boolean stale = report.isStale();
        for (DeviceStatusSnapshot.Device device : devices) {
            DeviceStatusSnapshot.Report<Integer> battery = device.getBatteryPercent();
            if (!battery.hasValue()) {
                text.append(deviceName(device)).append(": reading ")
                        .append(availability(battery)).append(". ");
                continue;
            }
            any = true;
            if (battery.isStale()) stale = true;
            text.append(deviceName(device)).append(": ")
                    .append(battery.getValue()).append(" per cent");
            if (battery.isStale()) text.append(", last reported value");
            DeviceStatusSnapshot.Report<Boolean> charging = device.getCharging();
            if (charging.isCurrent()) text.append(charging.getValue() ? ", charging" : ", not charging");
            else if (charging.isStale()) {
                stale = true;
                text.append(", charging state is stale");
            }
            text.append(". ");
        }
        if (!any) text.append("No current battery values have been reported.");
        String answer = text.toString().trim();
        return reply(answer, answer, null,
                !any || stale ? JarvisHologramView.Mode.ALERT : JarvisHologramView.Mode.CONFIRMING,
                !any || stale ? JarvisPalette.AMBER : JarvisPalette.CYAN_BRIGHT);
    }

    private Reply sessionReport(DeviceStatusSnapshot snapshot) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report =
                snapshot.getDevices();
        if (!report.hasValue()) return unavailableReport(report, "session inventory");
        int count = 0;
        boolean complete = true;
        StringBuilder details = new StringBuilder();
        for (DeviceStatusSnapshot.Device device : report.getValue()) {
            DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.ActiveSession>> sessions =
                    device.getActiveSessions();
            if (!sessions.isCurrent()) {
                complete = false;
                continue;
            }
            count += sessions.getValue().size();
            for (DeviceStatusSnapshot.ActiveSession session : sessions.getValue()) {
                if (details.length() > 0) details.append(" ");
                details.append(deviceName(device)).append(" reports ")
                        .append(session.getClientLabel()).append(" (")
                        .append(session.getConnectionState().isEmpty()
                                ? "state unknown" : session.getConnectionState())
                        .append(").");
            }
        }
        if (count == 0 && complete) {
            String answer = "No active browser sessions are currently reported, sir. That is a clean slate, not a failed connection.";
            return reply(answer, answer, null, JarvisHologramView.Mode.IDLE, JarvisPalette.CYAN);
        }
        if (count == 0) {
            String answer = "I cannot confirm an active-session total, sir. One or more session feeds are stale or unavailable. I would not present an old report as a live connection.";
            return reply(answer, answer, null, JarvisHologramView.Mode.ALERT, JarvisPalette.AMBER);
        }
        String answer = "I can verify " + count + " active "
                + plural(count, "session") + ". "
                + (details.length() == 0 ? "Session details are not available." : details)
                + (complete ? "" : " Some device session feeds are stale or unavailable, so this total is partial.");
        return reply(answer, answer, null,
                complete ? JarvisHologramView.Mode.CONFIRMING : JarvisHologramView.Mode.ALERT,
                complete ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.AMBER);
    }

    private Reply transferReport(DeviceStatusSnapshot snapshot) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report =
                snapshot.getDevices();
        if (!report.hasValue()) return unavailableReport(report, "transfer inventory");
        int count = 0;
        boolean complete = true;
        StringBuilder details = new StringBuilder();
        for (DeviceStatusSnapshot.Device device : report.getValue()) {
            DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Transfer>> transfers =
                    device.getActiveTransfers();
            if (!transfers.isCurrent()) {
                complete = false;
                continue;
            }
            count += transfers.getValue().size();
            for (DeviceStatusSnapshot.Transfer transfer : transfers.getValue()) {
                if (details.length() > 0) details.append(" ");
                details.append(transfer.getDirection().name().toLowerCase(Locale.ROOT))
                        .append(" on ").append(deviceName(device));
                if (!transfer.getFileName().isEmpty()) details.append(": ").append(transfer.getFileName());
                details.append(", ").append(transfer.getState().name().toLowerCase(Locale.ROOT))
                        .append(".");
            }
        }
        String answer;
        if (count == 0 && complete) {
            answer = "No active transfers are being reported, sir. I will not mistake an empty queue for a completed transfer.";
        } else if (count == 0) {
            answer = "I cannot confirm an active-transfer total, sir. One or more transfer feeds are stale or unavailable. No transfer should be assumed active or complete from an old report.";
        } else {
            answer = "There are " + count + " active "
                    + plural(count, "transfer") + " in the available current reports. "
                    + (details.length() == 0 ? "Transfer details are not available." : details)
                    + (complete ? "" : " Some device transfer feeds are stale or unavailable, so this is a partial picture.");
        }
        return reply(answer, answer, null,
                complete ? JarvisHologramView.Mode.CONFIRMING : JarvisHologramView.Mode.ALERT,
                complete ? JarvisPalette.CYAN_BRIGHT : JarvisPalette.AMBER);
    }

    private Reply connectionReport(DeviceStatusSnapshot snapshot, boolean offlineOnly) {
        DeviceStatusSnapshot.Report<List<DeviceStatusSnapshot.Device>> report =
                snapshot.getDevices();
        if (!report.hasValue()) return unavailableReport(report, "connection inventory");
        int matched = 0;
        int stale = 0;
        int unknown = 0;
        StringBuilder details = new StringBuilder();
        for (DeviceStatusSnapshot.Device device : report.getValue()) {
            DeviceStatusSnapshot.Report<DeviceStatusSnapshot.ConnectionState> state =
                    device.getConnection();
            if (state.isCurrent()) {
                boolean wanted = offlineOnly
                        ? state.getValue() == DeviceStatusSnapshot.ConnectionState.OFFLINE
                        : state.getValue() == DeviceStatusSnapshot.ConnectionState.ONLINE;
                if (wanted) {
                    matched++;
                    append(details, deviceName(device) + ".");
                }
            } else if (state.isStale()) {
                stale++;
            } else {
                unknown++;
            }
        }
        String answer = offlineOnly
                ? (matched == 0 && stale == 0 && unknown == 0
                    ? "No device is currently reporting offline, sir."
                    : matched + " currently reporting offline. "
                        + (details.length() == 0 ? "" : details)
                        + stale + " have stale reports and " + unknown + " are unverified.")
                : matched + " currently reporting online. "
                    + (details.length() == 0 ? "No device has a current online report." : details)
                    + stale + " stale and " + unknown + " unverified.";
        return reply(answer, answer, null,
                stale > 0 || unknown > 0 || (offlineOnly && matched > 0)
                        ? JarvisHologramView.Mode.ALERT : JarvisHologramView.Mode.CONFIRMING,
                stale > 0 || unknown > 0 || (offlineOnly && matched > 0)
                        ? JarvisPalette.AMBER : JarvisPalette.CYAN_BRIGHT);
    }

    private Reply unavailableReport(DeviceStatusSnapshot.Report<?> report, String subject) {
        String answer = "I cannot verify the " + subject + ", sir. The feed is "
                + availability(report) + ". "
                + (report.getDetail().isEmpty() ? "No further detail was supplied." : report.getDetail());
        return reply(answer, answer, null, JarvisHologramView.Mode.ALERT, JarvisPalette.AMBER);
    }

    private String availability(DeviceStatusSnapshot.Report<?> report) {
        if (report.isCurrent()) return "current";
        if (report.isStale()) return "stale";
        return report.getAvailability().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private String connectionPhrase(
            DeviceStatusSnapshot.Report<DeviceStatusSnapshot.ConnectionState> report) {
        if (!report.hasValue()) return availability(report);
        if (report.isStale()) return "stale connection report";
        return report.getValue().name().toLowerCase(Locale.ROOT);
    }

    private String deviceName(DeviceStatusSnapshot.Device device) {
        if (!device.getName().isEmpty()) return device.getName();
        if (!device.getModel().isEmpty()) return device.getModel();
        return "Device " + device.getId();
    }

    private boolean isNavigation(String command) {
        return command.startsWith("open ") || command.startsWith("go to ")
                || command.startsWith("take me to ") || command.startsWith("navigate to ")
                || command.startsWith("show me ") || command.startsWith("launch ");
    }

    private String destination(String command) {
        if (containsAny(command, "nodes", "node", "device mesh")) return "NODES";
        if (containsAny(command, "data", "storage", "files", "file manager", "transfers")) return "DATA";
        if (containsAny(command, "notes", "note")) return "NOTES";
        if (containsAny(command, "comms", "calls", "communications", "permissions")) return "COMMS";
        if (containsAny(command, "systems", "system diagnostics", "diagnostics")) return "SYSTEMS";
        if (containsAny(command, "core", "home", "dashboard", "overview")) return "CORE";
        return null;
    }

    private String destinationLabel(String route) {
        switch (route) {
            case "NODES": return "the device mesh";
            case "DATA": return "Data and Storage";
            case "NOTES": return "Notes";
            case "COMMS": return "Comms and Access";
            case "SYSTEMS": return "Systems Diagnostics";
            default: return "the Core overview";
        }
    }

    private boolean isGreeting(String command) {
        return command.equals("hi") || command.equals("hello") || command.equals("hey")
                || command.equals("howdy") || command.equals("hello jarvis")
                || command.equals("hi jarvis") || command.equals("hey jarvis")
                || command.equals("good morning") || command.equals("good afternoon")
                || command.equals("good evening");
    }

    private boolean isHelp(String command) {
        return command.equals("help") || command.startsWith("help me")
                || command.contains("commands");
    }

    private boolean containsAny(String text, String... values) {
        for (String value : values) if (text.contains(value)) return true;
        return false;
    }

    private String normalise(String raw) {
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private String choose(String[] options, String seed) {
        int index = Math.floorMod(seed.hashCode() + variationCursor++, options.length);
        return options[index];
    }

    private String plural(int count, String word) {
        return count == 1 ? word : word + "s";
    }

    private void append(StringBuilder target, String value) {
        if (target.length() > 0) target.append(" ");
        target.append(value);
    }

    private Reply reply(String text, String spoken, String route,
                        JarvisHologramView.Mode mode, int accent) {
        return new Reply(text, spoken, route, mode, accent);
    }
}
