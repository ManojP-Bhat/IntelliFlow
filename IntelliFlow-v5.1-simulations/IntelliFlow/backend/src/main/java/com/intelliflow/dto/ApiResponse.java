package com.intelliflow.dto;

/** Standard shape for error / message responses: {"success": false, "message": "..."} */
public record ApiResponse(boolean success, String message) {
    public static ApiResponse error(String message) {
        return new ApiResponse(false, message);
    }
    public static ApiResponse ok(String message) {
        return new ApiResponse(true, message);
    }
}
