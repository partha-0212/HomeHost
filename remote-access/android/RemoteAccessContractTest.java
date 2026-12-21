package com.mochihub.remote;

import java.io.FileInputStream;
import java.util.Arrays;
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
        check(number(contract, "command.maxStringBytes") == 256L,
                "maximum UTF-8 string size is pinned");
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
        for (String capability : expectedCapabilities) {
            String id = required(contract, "capability." + capability + ".id");
            check(id.matches("[a-z]+([.][a-z]+)+"), capability + " has a canonical catalogue ID");
            String[] operations = split(required(contract, "capability." + capability + ".operations"));
            check(operations.length > 0, capability + " has at least one allowed operation");
            for (String operation : operations) {
                check(Arrays.asList(expectedOperations).contains(operation),
                        capability + " references a known Java operation");
            }
            mappings++;
        }
        check(mappings == expectedCapabilities.length, "every Java capability has a canonical mapping");

        check(required(contract, "turn.method").equals("POST"), "TURN method is pinned");
        check(required(contract, "turn.path").equals("/turn-credentials"), "TURN path is pinned");
        check(number(contract, "turn.requestBodyBytes") == 0L, "TURN request is bodyless");
        check(number(contract, "turn.ttlSeconds") == 600L, "TURN credential TTL is pinned");
        check(number(contract, "turn.maxResponseBytes") == 65_536L, "TURN response byte cap is pinned");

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
