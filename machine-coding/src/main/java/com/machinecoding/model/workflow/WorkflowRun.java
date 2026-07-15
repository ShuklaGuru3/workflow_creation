package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowRun {

	private String id;
	private String definitionId;
	/**
	 * Frozen copy of the definition at start time so later edits do not affect this run.
	 */
	private WorkflowDefinition definitionSnapshot;
	private RunStatus status;
	@Builder.Default
	private Map<String, Object> collectedData = new HashMap<>();
	@Builder.Default
	private List<CompletedTaskRecord> completedTasks = new ArrayList<>();
	@Builder.Default
	private List<ActiveTaskState> activeTasks = new ArrayList<>();
	private Instant createdAt;
	private Instant updatedAt;
}
