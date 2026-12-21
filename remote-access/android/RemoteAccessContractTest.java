package com.mochihub.remote;

import java.io.FileInputStream;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Properties;

/** Verifies that Java's compiled v1 enums and limits match the shared machine-readable contract. */
public final class RemoteAccessContractTest {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected protocol-v1-contract.properties path.");
        Properties contract = new Properties();
        try (FileInputStream input = new FileInputStream(args[0])) {
            contract.load(input);
        }

        check(number(contract, "protocol.version") == RemoteCommandEnvelope.VERSION,
                "protocol version matches Java envelope");
        check(required(contract, "command.domain").equals(RemoteCommandEnvelope.DOMAIN_NAME),
                "command domain matches Java envelope");
        check(number(contract, "command.maxPayloadBytes") == RemoteCommandEnvelope.MAX_PAYLOAD_BYTES,
                "maximum payload bytes match Java envelope");
        check(number(contract, "command.maxLifetimeMs") == RemoteCommandEnvelope.MAX_COMMAND_LIFETIME_MS,
                "maximum command lifetime matches Java envelope");
        check(number(contract, "command.maxStringBytes") == RemoteCommandEnvelope.MAX_STRING_BYTES,
                "maximum UTF-8 string size matches Java envelope");
        check(number(contract, "command.maxSafeInteger") == RemoteCommandEnvelope.MAX_SAFE_INTEGER,
                "cross-runtime safe integer bound matches Java envelope");
        check(number(contract, "command.nonceBytes") == 32L, "nonce is 256 bits");
        check(number(contract, "command.signatureBytes") == 64L, "wire signature is P1363");

        String[] expectedCapabilities = split(required(contract, "command.capabilityEnums"));
        String[] actualCapabilities = Arrays.stream(RemoteCapabilityPolicy.Capability.values())
                .map(Enum::name).toArray(String[]::new);
        check(Arrays.equals(expectedCapabilities, actualCapabilities),
                "Java capability enum order/set matches the shared contract");

        String[] expectedOperations = split(required(contract, "command.operationEnums"));
        String[] actualOperations = Arrays.stream(RemoteCapabilityPolicy.Operation.values())
                .map(Enum::name).toArray(String[]::new);
        check(Arrays.equals(expectedOperations, actualOperations),
                "Java operation enum order/set matches the shared contract");

        int mappings = 0;
        long policyNow = 1_800_000_000_000L;
        EnumSet<RemoteCapabilityPolicy.Capability> allCapabilities =
                EnumSet.allOf(RemoteCapabilityPolicy.Capability.class);
        RemoteCapabilityPolicy.Context readyContext = new RemoteCapabilityPolicy.Context(
                "contract-owner", "contract-device", true, true, true, false,
                policyNow + 120_000L, 0L, true, true, true, true,
                true, true, true, true, true, allCapabilities);

        for (String capability : expectedCapabilities) {
            String id = required(contract, "capability." + capability + ".id");
            check(id.matches("[a-z]+([.][a-z]+)+"), capability + " has a canonical catalogue ID");
            String[] operations = split(required(contract, "capability." + capability + ".operations"));
            check(operations.length > 0, capability + " has at least one allowed operation");
            for (String operation : operations) {
                check(Arrays.asList(expectedOperations).contains(operation),
                        capability + " references a known Java operation");
            }

            RemoteCapabilityPolicy.Capability javaCapability =
                    RemoteCapabilityPolicy.Capability.valueOf(capability);
            for (RemoteCapabilityPolicy.Operation javaOperation : RemoteCapabilityPolicy.Operation.values()) {
                boolean expectedAllowed = Arrays.asList(operations).contains(javaOperation.name());
                RemoteCapabilityPolicy.Request request = new RemoteCapabilityPolicy.Request(
                        "contract-owner", "contract-device", javaCapability, javaOperation,
                        1L, policyNow, true, true);
                RemoteCapabilityPolicy.Decision decision =
                        RemoteCapabilityPolicy.evaluate(request, readyContext, policyNow);
                check(decision.allowed == expectedAllowed,
                        id + " / " + javaOperation + " must match the shared allow-list");
            }
            mappings++;
        }
        check(mappings == expectedCapabilities.length, "every Java capability has a canonical mapping");

        check(required(contract, "turn.method").equals("POST"), "TURN method is pinned");
        check(required(contract, "turn.path").equals("/turn-credentials"), "TURN path is pinned");
        check(number(contract, "turn.requestBodyBytes") == 0L, "TURN request is bodyless");
        check(required(contract, "turn.method").equals(TurnWorkerContract.METHOD), "native TURN HTTP method matches");
        check(required(contract, "turn.path").equals(TurnWorkerContract.PATH), "native TURN path matches");
        check(number(contract, "turn.requestBodyBytes") == TurnWorkerContract.REQUEST_BODY_BYTES,
                "native TURN request body is disabled");
        check(required(contract, "turn.relayProvider").equals(TurnWorkerContract.PROVIDER), "TURN provider identity matches");
        check(number(contract, "turn.successStatus") == TurnWorkerContract.SUCCESS_STATUS, "TURN success status matches");
        check(number(contract, "turn.preflightStatus") == TurnWorkerContract.PREFLIGHT_STATUS, "TURN preflight status matches");
        check(number(contract, "turn.ttlSeconds") == TurnWorkerContract.TTL_SECONDS, "TURN credential TTL matches");
        check(number(contract, "turn.expiryClockSkewMs") == TurnWorkerContract.EXPIRY_CLOCK_SKEW_MS,
                "TURN expiry clock-skew allowance matches");
        check(number(contract, "turn.issuanceStopBytes") == TurnWorkerContract.ISSUANCE_STOP_BYTES,
                "TURN issuance cutoff matches");
        check(number(contract, "command.maxSafeInteger") == TurnWorkerContract.MAX_SAFE_INTEGER,
                "native TURN JSON integer bound matches JavaScript safe integers");
        check(number(contract, "turn.maxResponseBytes") == TurnWorkerContract.MAX_RESPONSE_BYTES,
                "TURN response byte cap matches");
        check(number(contract, "turn.maxIceServers") == TurnWorkerContract.MAX_ICE_SERVERS,
                "TURN server count cap matches");
        check(number(contract, "turn.maxUrlsPerServer") == TurnWorkerContract.MAX_URLS_PER_SERVER,
                "TURN URL count cap matches");
        check(number(contract, "turn.maxIceUrlChars") == TurnWorkerContract.MAX_ICE_URL_CHARS,
                "TURN URL length cap matches");
        check(number(contract, "turn.maxCredentialFieldChars") == TurnWorkerContract.MAX_CREDENTIAL_FIELD_CHARS,
                "TURN credential field cap matches");
        for (String code : split(required(contract, "turn.errorCodes"))) {
            int expectedStatus = (int) number(contract, "turn.errorStatus." + code);
            check(TurnWorkerContract.expectedErrorStatus(code) == expectedStatus,
                    "native Worker error status matches for " + code);
        }
        check(TurnWorkerContract.expectedErrorStatus("unknown_error") == -1,
                "unknown native Worker error code rejected");

        System.out.println("RemoteAccessContractTest: shared protocol-v1 mappings and limits passed (" + mappings + " capabilities).");
    }

    private static long number(Properties properties, String key) {
        return Long.parseLong(required(properties, key));
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) throw new AssertionError("Missing contract key: " + key);
        return value.trim();
    }

    private static String[] split(String value) {
        return value.split(",");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
