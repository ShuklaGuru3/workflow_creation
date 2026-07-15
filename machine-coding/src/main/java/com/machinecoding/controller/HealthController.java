package com.machinecoding.controller;

import com.machinecoding.model.ApiResponse;
import com.machinecoding.service.SampleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class HealthController {

	private final SampleService sampleService;

	@GetMapping("/health")
	public ResponseEntity<ApiResponse<Map<String, String>>> health() {
		return ResponseEntity.ok(ApiResponse.success(Map.of(
				"status", "UP",
				"message", sampleService.getStatus()
		)));
	}
}
