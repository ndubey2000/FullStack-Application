package com.admitflow.Security.Auth.Utility;

import java.util.HashMap;


public class SecurityErrorResponseMapper {
    public static HashMap<String, Object> mapErrorResponse(int status, String error, String message, String path) {
        HashMap<String, Object> body = new HashMap<>();
        body.put("timestamp", System.currentTimeMillis());
        body.put("status", status);
        body.put("error", error);
        body.put("message", message);
        body.put("path", path);
        return body;
    }
    public static HashMap<String, Object> mapErrorResponse(int status, String error, String message) {
        HashMap<String, Object> body = new HashMap<>();
        body.put("timestamp", System.currentTimeMillis());
        body.put("status", status);
        body.put("error", error);
        body.put("message", message);
        return body;
    }
}
