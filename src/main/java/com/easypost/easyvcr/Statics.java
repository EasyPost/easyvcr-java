package com.easypost.easyvcr;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class Statics {
    public static final String VIA_RECORDING_HEADER_KEY = "X-Via-EasyVCR-Recording";
    /**
     * Default headers to censor (credential-related headers).
     */
    public static final List<String> DEFAULT_CREDENTIAL_HEADERS_TO_HIDE =
            new ArrayList<>(
                    Arrays.asList("Authorization", "Cookie", "Proxy-Authorization", "Set-Cookie", "X-Api-Key"));
    /**
     * Default parameters to censor (credential-related parameters).
     */
    public static final List<String> DEFAULT_CREDENTIAL_PARAMETERS_TO_HIDE = new ArrayList<>(
            Arrays.asList("api_key", "apiKey", "key", "api_token", "apiToken", "token", "access_token", "client_id",
                    "client_secret", "id_token", "password", "refresh_token", "secret", "username"));
    /**
     * Default string to use to censor sensitive information.
     */
    public static final String DEFAULT_CENSOR_TEXT = "*****";

    /**
     * Get a map of the EasyVCR replay headers.
     * @return a map of the EasyVCR replay headers.
     */
    public static Map<String, String> getReplayHeaders() {
        Map<String, String> replayHeaders = new HashMap<String, String>();
        replayHeaders.put(VIA_RECORDING_HEADER_KEY, "true");
        return replayHeaders;
    }
}
