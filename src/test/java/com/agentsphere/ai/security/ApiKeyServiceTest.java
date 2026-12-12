package com.agentsphere.ai.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiKeyServiceTest {

    private final ApiKeyService apiKeyService =
            new ApiKeyService();

    @Test
    void shouldGenerateSecureApiKey() {

        String apiKey = apiKeyService.generateApiKey();

        assertNotNull(apiKey);
        assertTrue(apiKey.startsWith("as_"));
        assertEquals(46, apiKey.length());
    }

    @Test
    void shouldGenerateUniqueApiKeys() {

        String firstKey = apiKeyService.generateApiKey();
        String secondKey = apiKeyService.generateApiKey();

        assertNotEquals(firstKey, secondKey);
    }

    @Test
    void shouldGenerateConsistentHash() {

        String apiKey = "as_test123";

        String firstHash = apiKeyService.hashApiKey(apiKey);
        String secondHash = apiKeyService.hashApiKey(apiKey);

        assertEquals(firstHash, secondHash);
        assertEquals(64, firstHash.length());
    }

    @Test
    void shouldRejectEmptyApiKey() {

        assertThrows(
                IllegalArgumentException.class,
                () -> apiKeyService.hashApiKey("")
        );
    }
}