package com.machinecoding.service.engine;

import com.machinecoding.exception.BadRequestException;
import com.machinecoding.model.workflow.ActiveTaskState;
import com.machinecoding.model.workflow.BranchRule;
import com.machinecoding.model.workflow.CompletedTaskRecord;
import com.machinecoding.model.workflow.RunStatus;
import com.machinecoding.model.workflow.TaskDefinition;
import com.machinecoding.model.workflow.TaskType;
import com.machinecoding.model.workflow.WorkflowDefinition;
import com.machinecoding.model.workflow.WorkflowRun;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Advances a run past automatic (BRANCHING / TERMINAL) tasks until a human
 * DATA_ENTRY task is waiting or the run completes.
 */
@Component
public class WorkflowEngine {

	public void start(WorkflowRun run) {
		WorkflowDefinition def = run.getDefinitionSnapshot();
		activateTask(run, def.getEntryTaskId());
		advance(run);
	}

	/**
	 * Marks the active DATA_ENTRY task complete, follows its nextTaskId, then auto-advances.
	 */
	public void completeDataEntry(WorkflowRun run, TaskDefinition completedTask, Map<String, Object> output) {
		completeActive(run, completedTask, output);
		if (completedTask.getNextTaskId() == null || completedTask.getNextTaskId().isBlank()) {
			throw new BadRequestException("DATA_ENTRY task '" + completedTask.getId() + "' has no nextTaskId");
		}
		activateTask(run, completedTask.getNextTaskId());
		advance(run);
	}

	public void advance(WorkflowRun run) {
		if (run.getStatus() != RunStatus.RUNNING) {
			return;
		}

		int guard = 0;
		while (run.getStatus() == RunStatus.RUNNING && guard++ < 100) {
			if (run.getActiveTasks().isEmpty()) {
				return;
			}

			ActiveTaskState active = run.getActiveTasks().get(0);
			TaskDefinition task = requireTask(run, active.getTaskId());

			if (task.getType() == TaskType.DATA_ENTRY) {
				return;
			}

			if (task.getType() == TaskType.TERMINAL) {
				completeActive(run, task, Map.of());
				run.setStatus(RunStatus.COMPLETED);
				run.setUpdatedAt(Instant.now());
				return;
			}

			if (task.getType() == TaskType.BRANCHING) {
				String nextId = resolveBranch(task, run.getCollectedData());
				completeActive(run, task, Map.of("chosenNext", nextId, "matchedBy", "expression-or-fallback"));
				activateTask(run, nextId);
				continue;
			}

			throw new BadRequestException("Unknown task type: " + task.getType());
		}

		throw new BadRequestException("Workflow advance exceeded safety limit; check for cycles");
	}

	private String resolveBranch(TaskDefinition task, Map<String, Object> data) {
		List<BranchRule> rules = task.getRules() == null ? List.of() : task.getRules();
		for (BranchRule rule : rules) {
			Optional<Boolean> result = ExpressionEvaluator.evaluate(rule.getExpression(), data);
			if (result.isPresent() && Boolean.TRUE.equals(result.get())) {
				return rule.getNextTaskId();
			}
			// missing field or false → try next rule
		}
		if (task.getFallbackNextTaskId() == null || task.getFallbackNextTaskId().isBlank()) {
			throw new BadRequestException(
					"BRANCHING task '" + task.getId() + "' matched no rule and has no fallbackNextTaskId");
		}
		return task.getFallbackNextTaskId();
	}

	private void activateTask(WorkflowRun run, String taskId) {
		TaskDefinition task = requireTask(run, taskId);
		ActiveTaskState state = ActiveTaskState.builder()
				.taskId(task.getId())
				.type(task.getType())
				.currentStepIndex(0)
				.stepDrafts(new HashMap<>())
				.build();
		// pre emptive measure ~ we are sure that we are initiating a start
		run.getActiveTasks().clear();
		run.getActiveTasks().add(state);
		run.setUpdatedAt(Instant.now());
	}

	private void completeActive(WorkflowRun run, TaskDefinition task, Map<String, Object> output) {
		run.getActiveTasks().clear();
		run.getCompletedTasks().add(CompletedTaskRecord.builder()
				.taskId(task.getId())
				.type(task.getType())
				.completedAt(Instant.now())
				.output(output.isEmpty() ? null : output)
				.build());
		run.setUpdatedAt(Instant.now());
	}

	private TaskDefinition requireTask(WorkflowRun run, String taskId) {
		TaskDefinition task = run.getDefinitionSnapshot().getTasks().get(taskId);
		if (task == null) {
			throw new BadRequestException("Task '" + taskId + "' not found in definition snapshot");
		}
		return task;
	}
}
