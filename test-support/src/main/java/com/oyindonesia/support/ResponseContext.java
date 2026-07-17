package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ResponseContext {

    private static final Gson GSON = new Gson();

    private final Map<String, Map<String, Object>> stepResponses = new HashMap<>();

    public void addResponse(int stepIndex, String responseBodyJson) {
        if (responseBodyJson != null && !responseBodyJson.isBlank()) {
            Map<String, Object> map = GSON.fromJson(responseBodyJson,
                    new TypeToken<Map<String, Object>>() {}.getType());
            stepResponses.put("step[" + stepIndex + "]", map);
            // Backward compatibility for single step
            stepResponses.put("response", map);
        }
    }

    public Object resolve(Object value) {
        if (value instanceof String str && str.startsWith("$")) {
            return extractValue(str);
        }
        return value;
    }

    public String resolveTemplate(String template) {
        Pattern pattern = Pattern.compile("\\$([a-zA-Z0-9\\[\\]\\.]+)");
        Matcher matcher = pattern.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String fullPath = matcher.group(0);
            Object resolved = extractValue(fullPath);
            String replacement = resolved == null ? matcher.group(0)
                    : String.valueOf(resolved instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)
                            ? d.longValue() : resolved);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private Object extractValue(String path) {
        // path looks like $response.id or $step[0].response.id
        String withoutPrefix = path.substring(1); // remove $
        
        String keyPart;
        String fieldPart;
        
        if (withoutPrefix.startsWith("step[")) {
            int closeBracket = withoutPrefix.indexOf("]");
            keyPart = withoutPrefix.substring(0, closeBracket + 1);
            // skip ].response.
            int nextDot = withoutPrefix.indexOf(".", closeBracket + 1);
            int secondDot = withoutPrefix.indexOf(".", nextDot + 1);
            if (secondDot != -1) {
                fieldPart = withoutPrefix.substring(secondDot + 1);
            } else {
                return null;
            }
        } else if (withoutPrefix.startsWith("response.")) {
            keyPart = "response";
            fieldPart = withoutPrefix.substring("response.".length());
        } else {
            return null;
        }

        Map<String, Object> map = stepResponses.get(keyPart);
        if (map == null) return null;
        
        return map.get(fieldPart);
    }
}
