package com.easypost.easyvcr;

/**
 * Censors anything that looks like a well-known credential, regardless of the name it is stored under.
 * Detects EasyPost, AWS, GitHub, Google, Slack and Stripe keys, JSON Web Tokens, Basic/Bearer credentials
 * and private keys.
 * This is a safety net, not a replacement for censoring known names: it can't recognize passwords or other
 * free-form secrets.
 */
public final class SecretCensorElement extends RegexCensorElement {
    // Only add formats that are distinctive enough to not match ordinary data
    private static final String SECRET_PATTERN =
            "\\bEZ[AT]K[A-Za-z0-9]{54,}" // EasyPost
            + "|\\b(?:AKIA|ASIA)[A-Z2-7]{16}\\b" // AWS
            + "|\\bgh[pousr]_[A-Za-z0-9]{36,}|\\bgithub_pat_[A-Za-z0-9_]{36,}" // GitHub
            + "|\\bAIza[A-Za-z0-9_-]{35}" // Google
            + "|\\bxox[a-z]-[A-Za-z0-9-]{10,}" // Slack
            + "|\\b(?:sk|rk)_(?:live|test)_[A-Za-z0-9]{16,}|\\bwhsec_[A-Za-z0-9]{16,}" // Stripe
            + "|\\beyJ[A-Za-z0-9_-]{10,}\\.eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]*" // JSON Web Token
            + "|\\b(?:[Bb]earer|[Bb]asic) [A-Za-z0-9+/._~-]{16,}=*" // Authorization header value
            + "|-----BEGIN [A-Z ]*PRIVATE KEY-----(?s:.*?)(?:-----END [A-Z ]*PRIVATE KEY-----|\\z)";

    /**
     * Constructor.
     */
    public SecretCensorElement() {
        super(SECRET_PATTERN, true);
    }

    /**
     * Names are never credentials, only values are.
     *
     * @param key The name to check.
     * @return False.
     */
    @Override
    public boolean matches(String key) {
        return false;
    }

    /**
     * Return whether the value contains a well-known credential.
     *
     * @param foundValue The value to check.
     * @return True if the value contains a credential.
     */
    @Override
    boolean matchesValue(Object foundValue) {
        return foundValue instanceof String && super.matches((String) foundValue);
    }
}
