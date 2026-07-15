package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskDefinition {

	private String id;
	private String name;
	private TaskType type;

	/** DATA_ENTRY: ordered human steps. Task completes after the final step is finished. */
	@Builder.Default
	private List<StepDefinition> steps = new ArrayList<>();
	/** DATA_ENTRY: static next task after completion. */
	private String nextTaskId;

	/** BRANCHING: first matching spell expression wins. */
	@Builder.Default
	private List<BranchRule> rules = new ArrayList<>();
	/** BRANCHING: used when no rule matches (including missing fields). */
	private String fallbackNextTaskId;
}
