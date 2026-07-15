package com.machinecoding.service;

import com.machinecoding.model.workflow.BranchRule;
import com.machinecoding.model.workflow.FieldDefinition;
import com.machinecoding.model.workflow.StepDefinition;
import com.machinecoding.model.workflow.TaskDefinition;
import com.machinecoding.model.workflow.WorkflowDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DefinitionSnapshotter {

	private DefinitionSnapshotter() {
	}

	static WorkflowDefinition copy(WorkflowDefinition source) {
		Map<String, TaskDefinition> tasks = new LinkedHashMap<>();
		if (source.getTasks() != null) {
			for (Map.Entry<String, TaskDefinition> entry : source.getTasks().entrySet()) {
				tasks.put(entry.getKey(), copyTask(entry.getValue()));
			}
		}
		return WorkflowDefinition.builder()
				.id(source.getId())
				.name(source.getName())
				.entryTaskId(source.getEntryTaskId())
				.tasks(tasks)
				.createdAt(source.getCreatedAt())
				.build();
	}

	private static TaskDefinition copyTask(TaskDefinition source) {
		List<StepDefinition> steps = new ArrayList<>();
		if (source.getSteps() != null) {
			for (StepDefinition step : source.getSteps()) {
				steps.add(copyStep(step));
			}
		}

		List<BranchRule> rules = new ArrayList<>();
		if (source.getRules() != null) {
			for (BranchRule rule : source.getRules()) {
				rules.add(BranchRule.builder()
						.expression(rule.getExpression())
						.nextTaskId(rule.getNextTaskId())
						.build());
			}
		}

		return TaskDefinition.builder()
				.id(source.getId())
				.name(source.getName())
				.type(source.getType())
				.steps(steps)
				.nextTaskId(source.getNextTaskId())
				.rules(rules)
				.fallbackNextTaskId(source.getFallbackNextTaskId())
				.build();
	}

	private static StepDefinition copyStep(StepDefinition source) {
		List<FieldDefinition> fields = new ArrayList<>();
		if (source.getFields() != null) {
			for (FieldDefinition field : source.getFields()) {
				fields.add(FieldDefinition.builder()
						.key(field.getKey())
						.label(field.getLabel())
						.type(field.getType())
						.required(field.isRequired())
						.options(field.getOptions() == null ? null : new ArrayList<>(field.getOptions()))
						.build());
			}
		}
		return StepDefinition.builder()
				.id(source.getId())
				.fields(fields)
				.build();
	}
}
