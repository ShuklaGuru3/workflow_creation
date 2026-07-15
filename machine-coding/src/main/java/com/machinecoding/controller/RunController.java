package com.machinecoding.controller;

import com.machinecoding.dto.SubmitTaskRequest;
import com.machinecoding.model.ApiResponse;
import com.machinecoding.model.workflow.WorkflowRun;
import com.machinecoding.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/runs")
@RequiredArgsConstructor
public class RunController {

	private final WorkflowService workflowService;

	@GetMapping("/{runId}")
	public ResponseEntity<ApiResponse<WorkflowRun>> get(@PathVariable String runId) {
		return ResponseEntity.ok(ApiResponse.success(workflowService.getRun(runId)));
	}

	@PostMapping("/{runId}/submit")
	public ResponseEntity<ApiResponse<WorkflowRun>> submit(
			@PathVariable String runId,
			@RequestBody SubmitTaskRequest request) {
		return ResponseEntity.ok(ApiResponse.success("Submission applied", workflowService.submit(runId, request)));
	}

	@PostMapping("/{runId}/cancel")
	public ResponseEntity<ApiResponse<WorkflowRun>> cancel(@PathVariable String runId) {
		return ResponseEntity.ok(ApiResponse.success("Run cancelled", workflowService.cancel(runId)));
	}
}
