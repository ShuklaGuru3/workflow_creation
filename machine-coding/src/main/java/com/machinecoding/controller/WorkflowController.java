package com.machinecoding.controller;

import com.machinecoding.dto.CreateWorkflowRequest;
import com.machinecoding.model.ApiResponse;
import com.machinecoding.model.workflow.WorkflowDefinition;
import com.machinecoding.model.workflow.WorkflowRun;
import com.machinecoding.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workflows")
@RequiredArgsConstructor
public class WorkflowController {

	// this should be auto wired
	private final WorkflowService workflowService;

	@PostMapping
	public ResponseEntity<ApiResponse<WorkflowDefinition>> create(@RequestBody CreateWorkflowRequest request) {
		WorkflowDefinition created = workflowService.createDefinition(request);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Workflow definition created", created));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ApiResponse<WorkflowDefinition>> get(@PathVariable String id) {
		return ResponseEntity.ok(ApiResponse.success(workflowService.getDefinition(id)));
	}

	@PostMapping("/{id}/runs")
	public ResponseEntity<ApiResponse<WorkflowRun>> startRun(@PathVariable String id) {
		WorkflowRun run = workflowService.startRun(id);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Workflow run started", run));
	}
}
