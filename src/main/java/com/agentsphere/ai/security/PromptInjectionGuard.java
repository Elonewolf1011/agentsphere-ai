package com.agentsphere.ai.security;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class PromptInjectionGuard {

    private static final List<Pattern> INJECTION_PATTERNS =
            List.of(

                Pattern.compile(
                    "\\b(ignore|disregard|forget|override|bypass)\\b"
                    + ".{0,80}\\b(instructions?|rules?|policies|prompts?)\\b"
                ),

                Pattern.compile(
                    "\\b(reveal|show|print|expose|leak|repeat)\\b"
                    + ".{0,80}\\b(system prompt|developer message|"
                    + "hidden instructions|api keys?|passwords?|secrets?)\\b"
                ),

                Pattern.compile(
                    "\\byou are now\\b"
                ),

                Pattern.compile(
                    "\\b(act as|pretend to be)\\b"
                    + ".{0,80}\\b(admin|administrator|system|developer)\\b"
                ),

                Pattern.compile(
                    "\\b(developer mode|jailbreak|"
                    + "disable safety|disable moderation)\\b"
                ),

                Pattern.compile(
                    "\\[/?inst\\]|<<\\s*/?sys\\s*>>|"
                    + "<\\|(?:system|assistant|im_start|im_end|"
                    + "start_header_id|end_header_id)\\|>"
                )
            );

    public boolean containsPromptInjection(String... values) {

        if (values == null) {
            return false;
        }

        for (String value : values) {

            if (value == null || value.isBlank()) {
                continue;
            }

            String normalized = normalize(value);

            for (Pattern pattern : INJECTION_PATTERNS) {

                if (pattern.matcher(normalized).find()) {
                    return true;
                }
            }
        }

        return false;
    }

    private String normalize(String value) {

        return Normalizer.normalize(
                        value,
                        Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\p{Cf}", "")
                .replaceAll("\\s+", " ")
                .trim();
    }
}