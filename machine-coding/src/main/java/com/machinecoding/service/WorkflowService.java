package com.machinecoding.service;

import com.machinecoding.dto.CreateWorkflowRequest;
import com.machinecoding.dto.SubmitTaskRequest;
import com.machinecoding.exception.BadRequestException;
import com.machinecoding.exception.ConflictException;
import com.machinecoding.exception.ResourceNotFoundException;
import com.machinecoding.model.workflow.ActiveTaskState;
import com.machinecoding.model.workflow.FieldDefinition;
import com.machinecoding.model.workflow.FieldType;
import com.machinecoding.model.workflow.RunStatus;
import com.machinecoding.model.workflow.StepDefinition;
import com.machinecoding.model.workflow.SubmitMode;
import com.machinecoding.model.workflow.TaskDefinition;
import com.machinecoding.model.workflow.TaskType;
import com.machinecoding.model.workflow.WorkflowDefinition;
import com.machinecoding.model.workflow.WorkflowRun;
import com.machinecoding.repository.WorkflowDefinitionRepository;
import com.machinecoding.repository.WorkflowRunRepository;
import com.machinecoding.service.engine.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkflowService {

	private final WorkflowDefinitionRepository definitionRepository;
	private final WorkflowRunRepository runRepository;
	private final WorkflowEngine workflowEngine;

	public WorkflowDefinition createDefinition(CreateWorkflowRequest request) {
		validateDefinition(request);

		WorkflowDefinition definition = WorkflowDefinition.builder()
				.id(UUID.randomUUID().toString())
				.name(request.getName())
				.entryTaskId(request.getEntryTaskId())
				.tasks(new LinkedHashMap<>(request.getTasks()))
				.createdAt(Instant.now())
				.build();

		return definitionRepository.save(definition);
	}

	public WorkflowDefinition getDefinition(String id) {
		return definitionRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Workflow definition not found: " + id));
	}

	public WorkflowRun startRun(String definitionId) {
		WorkflowDefinition definition = getDefinition(definitionId);
		WorkflowDefinition snapshot = DefinitionSnapshotter.copy(definition);

		WorkflowRun run = WorkflowRun.builder()
				.id(UUID.randomUUID().toString())
				.definitionId(definition.getId())
				.definitionSnapshot(snapshot)
				.status(RunStatus.RUNNING)
				.collectedData(new HashMap<>())
				.completedTasks(new ArrayList<>())
				.activeTasks(new ArrayList<>())
				.createdAt(Instant.now())
				.updatedAt(Instant.now())
				.build();

		workflowEngine.start(run);
		return runRepository.save(run);
	}

	public WorkflowRun getRun(String runId) {
		return runRepository.findById(runId)
				.orElseThrow(() -> new ResourceNotFoundException("Workflow run not found: " + runId));
	}

	public WorkflowRun submit(String runId, SubmitTaskRequest request) {
		WorkflowRun run = getRun(runId);

		if (run.getStatus() != RunStatus.RUNNING) {
			throw new ConflictException("Run is not in progress; status=" + run.getStatus());
		}
		if (run.getActiveTasks().isEmpty()) {
			throw new ConflictException("Run has no active task to submit to");
		}

		ActiveTaskState active = run.getActiveTasks().get(0);
		TaskDefinition task = run.getDefinitionSnapshot().getTasks().get(active.getTaskId());
		if (task == null || task.getType() != TaskType.DATA_ENTRY) {
			throw new ConflictException("Current active task is not a DATA_ENTRY task");
		}

		if (request.getMode() == null) {
			throw new BadRequestException("mode is required: SAVE or FINISH");
		}

		List<StepDefinition> steps = task.getSteps();
		if (steps == null || steps.isEmpty()) {
			throw new BadRequestException("DATA_ENTRY task '" + task.getId() + "' has no steps");
		}
		if (active.getCurrentStepIndex() < 0 || active.getCurrentStepIndex() >= steps.size()) {
			throw new BadRequestException("Invalid current step index on active task");
		}

		StepDefinition step = steps.get(active.getCurrentStepIndex());
		Map<String, Object> incoming = request.getData() == null ? Map.of() : request.getData();

		if (request.getMode() == SubmitMode.SAVE) {
			Map<String, Object> draft = new HashMap<>(
					active.getStepDrafts().getOrDefault(step.getId(), Map.of()));
			draft.putAll(incoming);
			active.getStepDrafts().put(step.getId(), draft);
			run.setUpdatedAt(Instant.now());
			return runRepository.save(run);
		}

		// FINISH: merge draft + incoming, validate, then advance step or complete task
		Map<String, Object> merged = new HashMap<>(
				active.getStepDrafts().getOrDefault(step.getId(), Map.of()));
		merged.putAll(incoming);
		validateStepData(step, merged);
		Map<String, Object> normalized = normalizeStepData(step, merged);
		active.getStepDrafts().put(step.getId(), normalized);

		boolean lastStep = active.getCurrentStepIndex() == steps.size() - 1;
		if (!lastStep) {
			active.setCurrentStepIndex(active.getCurrentStepIndex() + 1);
			run.setUpdatedAt(Instant.now());
			return runRepository.save(run);
		}

		Map<String, Object> taskOutput = flattenStepDrafts(task, active);
		run.getCollectedData().putAll(taskOutput);

		Map<String, Object> completionOutput = new LinkedHashMap<>(taskOutput);
		workflowEngine.completeDataEntry(run, task, completionOutput);
		return runRepository.save(run);
	}

	public WorkflowRun cancel(String runId) {
		WorkflowRun run = getRun(runId);
		if (run.getStatus() != RunStatus.RUNNING) {
			throw new ConflictException("Only RUNNING runs can be cancelled; status=" + run.getStatus());
		}
		run.setStatus(RunStatus.CANCELLED);
		run.getActiveTasks().clear();
		run.setUpdatedAt(Instant.now());
		return runRepository.save(run);
	}

	private Map<String, Object> flattenStepDrafts(TaskDefinition task, ActiveTaskState active) {
		Map<String, Object> output = new LinkedHashMap<>();
		for (StepDefinition step : task.getSteps()) {
			Map<String, Object> draft = active.getStepDrafts().getOrDefault(step.getId(), Map.of());
			output.putAll(draft);
		}
		return output;
	}

	private void validateStepData(StepDefinition step, Map<String, Object> data) {
		Set<String> allowed = new HashSet<>();
		for (FieldDefinition field : step.getFields()) {
			allowed.add(field.getKey());
			Object value = data.get(field.getKey());
			if (field.isRequired() && (value == null || (value instanceof String s && s.isBlank()))) {
				throw new BadRequestException("Required field missing: " + field.getKey());
			}
			if (value == null) {
				continue;
			}
			validateFieldValue(field, value);
		}
		for (String key : data.keySet()) {
			if (!allowed.contains(key)) {
				throw new BadRequestException("Unknown field for this step: " + key);
			}
		}
	}

	private Map<String, Object> normalizeStepData(StepDefinition step, Map<String, Object> data) {
		Map<String, Object> normalized = new LinkedHashMap<>();
		for (FieldDefinition field : step.getFields()) {
			if (!data.containsKey(field.getKey())) {
				continue;
			}
			normalized.put(field.getKey(), normalizeValue(field, data.get(field.getKey())));
		}
		return normalized;
	}

	private Object normalizeValue(FieldDefinition field, Object value) {
		if (value == null) {
			return null;
		}
		return switch (field.getType()) {
			case NUMBER -> {
				if (value instanceof Number n) {
					yield n;
				}
				String s = String.valueOf(value);
				yield s.contains(".") ? Double.parseDouble(s) : Long.parseLong(s);
			}
			case BOOLEAN -> {
				if (value instanceof Boolean b) {
					yield b;
				}
				yield Boolean.parseBoolean(String.valueOf(value));
			}
			case MULTI_SELECT -> value;
			default -> value;
		};
	}

	private void validateFieldValue(FieldDefinition field, Object value) {
		switch (field.getType()) {
			case NUMBER -> {
				if (!(value instanceof Number) && !isNumericString(value)) {
					throw new BadRequestException("Field '" + field.getKey() + "' must be a number");
				}
			}
			case BOOLEAN -> {
				if (!(value instanceof Boolean) && !(value instanceof String s
						&& ("true".equalsIgnoreCase(s) || "false".equalsIgnoreCase(s)))) {
					throw new BadRequestException("Field '" + field.getKey() + "' must be true or false");
				}
			}
			case SINGLE_SELECT -> {
				String s = String.valueOf(value);
				if (field.getOptions() != null && !field.getOptions().contains(s)) {
					throw new BadRequestException("Field '" + field.getKey() + "' must be one of " + field.getOptions());
				}
			}
			case MULTI_SELECT -> {
				if (!(value instanceof List<?> list)) {
					throw new BadRequestException("Field '" + field.getKey() + "' must be an array");
				}
				if (field.getOptions() != null) {
					for (Object item : list) {
						if (!field.getOptions().contains(String.valueOf(item))) {
							throw new BadRequestException(
									"Field '" + field.getKey() + "' contains invalid option: " + item);
						}
					}
				}
			}
			case TEXT -> {
				// any scalar string-compatible value is fine
			}
			default -> throw new BadRequestException("Unsupported field type: " + field.getType());
		}
	}

	private boolean isNumericString(Object value) {
		try {
			Double.parseDouble(String.valueOf(value));
			return true;
		} catch (NumberFormatException ex) {
			return false;
		}
	}

	private void validateDefinition(CreateWorkflowRequest request) {
		if (request.getName() == null || request.getName().isBlank()) {
			throw new BadRequestException("name is required");
		}
		if (request.getEntryTaskId() == null || request.getEntryTaskId().isBlank()) {
			throw new BadRequestException("entryTaskId is required");
		}
		if (request.getTasks() == null || request.getTasks().isEmpty()) {
			throw new BadRequestException("tasks map is required");
		}
		if (!request.getTasks().containsKey(request.getEntryTaskId())) {
			throw new BadRequestException("entryTaskId not found in tasks: " + request.getEntryTaskId());
		}

		for (Map.Entry<String, TaskDefinition> entry : request.getTasks().entrySet()) {
			TaskDefinition task = entry.getValue();
			if (task.getId() == null || task.getId().isBlank()) {
				task.setId(entry.getKey());
			}
			if (!entry.getKey().equals(task.getId())) {
				throw new BadRequestException("Task map key '" + entry.getKey() + "' must match task.id");
			}
			if (task.getType() == null) {
				throw new BadRequestException("Task '" + task.getId() + "' is missing type");
			}

			switch (task.getType()) {
				case DATA_ENTRY -> validateDataEntry(task, request.getTasks());
				case BRANCHING -> validateBranching(task, request.getTasks());
				case TERMINAL -> {
					// no outgoing edges
				}
			}
		}
	}

	private void validateDataEntry(TaskDefinition task, Map<String, TaskDefinition> tasks) {
		if (task.getSteps() == null || task.getSteps().isEmpty()) {
			throw new BadRequestException("DATA_ENTRY task '" + task.getId() + "' needs at least one step");
		}
		if (task.getNextTaskId() == null || !tasks.containsKey(task.getNextTaskId())) {
			throw new BadRequestException("DATA_ENTRY task '" + task.getId() + "' has invalid nextTaskId");
		}
		Set<String> keys = new HashSet<>();
		for (StepDefinition step : task.getSteps()) {
			if (step.getId() == null || step.getId().isBlank()) {
				throw new BadRequestException("Step in task '" + task.getId() + "' is missing id");
			}
			if (step.getFields() == null || step.getFields().isEmpty()) {
				throw new BadRequestException("Step '" + step.getId() + "' has no fields");
			}
			for (FieldDefinition field : step.getFields()) {
				if (field.getKey() == null || field.getKey().isBlank()) {
					throw new BadRequestException("Field in step '" + step.getId() + "' is missing key");
				}
				if (field.getType() == null) {
					throw new BadRequestException("Field '" + field.getKey() + "' is missing type");
				}
				if (!keys.add(field.getKey())) {
					throw new BadRequestException("Duplicate field key across steps: " + field.getKey());
				}
				if ((field.getType() == FieldType.SINGLE_SELECT || field.getType() == FieldType.MULTI_SELECT)
						&& (field.getOptions() == null || field.getOptions().isEmpty())) {
					throw new BadRequestException("Select field '" + field.getKey() + "' requires options");
				}
			}
		}
	}

	private void validateBranching(TaskDefinition task, Map<String, TaskDefinition> tasks) {
		if (task.getFallbackNextTaskId() == null || !tasks.containsKey(task.getFallbackNextTaskId())) {
			throw new BadRequestException("BRANCHING task '" + task.getId() + "' has invalid fallbackNextTaskId");
		}
		if (task.getRules() != null) {
			for (var rule : task.getRules()) {
				if (rule.getExpression() == null || rule.getExpression().isBlank()) {
					throw new BadRequestException("BRANCHING rule on '" + task.getId() + "' needs expression");
				}
				if (rule.getNextTaskId() == null || !tasks.containsKey(rule.getNextTaskId())) {
					throw new BadRequestException(
							"BRANCHING rule on '" + task.getId() + "' has invalid nextTaskId");
				}
			}
		}
	}
}
