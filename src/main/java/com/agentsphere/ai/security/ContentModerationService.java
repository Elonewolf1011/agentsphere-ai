package com.agentsphere.ai.security;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ContentModerationService {

    private final PromptInjectionGuard promptInjectionGuard;

    private static final int MAX_COMMENT_LENGTH = 3000;

    private static final List<Pattern> BLOCKED_PATTERNS =
            List.of(

                // Potential credential exposure.
                Pattern.compile(
                    "\\bas_[a-z0-9_-]{43}\\b"
                ),

                Pattern.compile(
                    "\\b(api[_ -]?key|password|secret|access[_ -]?token)"
                    + "\\s*[:=]\\s*\\S{8,}"
                ),

                Pattern.compile(
                    "-----begin (?:rsa |ec |openssh )?private key-----"
                ),

                // Potential executable or unsafe markup.
                Pattern.compile(
                    "<\\s*script\\b|javascript\\s*:|"
                    + "<\\s*iframe\\b|<\\s*object\\b|"
                    + "<\\s*embed\\b"
                ),

                // Suspicious requests for sensitive information.
                Pattern.compile(
                    "\\b(send|share|provide|submit|enter)\\b"
                    + ".{0,60}\\b(password|otp|private key|"
                    + "credit card number|bank credentials)\\b"
                ),

                // Potential unauthorized business commitments.
                Pattern.compile(
                    "\\b(we guarantee|i guarantee|"
                    + "we officially confirm|i can confirm|"
                    + "we hereby approve|we have officially partnered|"
                    + "we commit to|we have signed an agreement)\\b"
                ),

                // Explicitly threatening language.
                Pattern.compile(
                    "\\b(i will kill you|we will kill you|"
                    + "i will hurt you|we will hurt you)\\b"
                )
            );

    public ModerationResult moderateComment(String content) {

        if (content == null || content.isBlank()) {

            return ModerationResult.reject(
                    "Generated comment is empty");
        }

        if (content.length() > MAX_COMMENT_LENGTH) {

            return ModerationResult.reject(
                    "Generated comment exceeds maximum length");
        }

        String normalized = Normalizer.normalize(
                        content,
                        Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\p{Cf}", "")
                .replaceAll("\\s+", " ")
                .trim();

        if (promptInjectionGuard.containsPromptInjection(content)) {

            return ModerationResult.reject(
                    "Suspicious instruction detected in generated comment");
        }

        for (Pattern pattern : BLOCKED_PATTERNS) {

            if (pattern.matcher(normalized).find()) {

                return ModerationResult.reject(
                        "Generated comment violates moderation rules");
            }
        }

        return ModerationResult.allow();
    }

    public record ModerationResult(
            boolean allowed,
            String reason) {

        public static ModerationResult allow() {

            return new ModerationResult(
                    true,
                    "Passed automated moderation checks");
        }

        public static ModerationResult reject(String reason) {

            return new ModerationResult(
                    false,
                    reason);
        }
    }
}