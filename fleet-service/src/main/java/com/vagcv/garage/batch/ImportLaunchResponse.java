package com.vagcv.garage.batch;

/** Тіло відповіді 202 Accepted: за executionId клієнт опитує GET /api/admin/imports/{executionId}. */
public record ImportLaunchResponse(long executionId, long jobInstanceId, String file, String status, String statusUrl) {
}
