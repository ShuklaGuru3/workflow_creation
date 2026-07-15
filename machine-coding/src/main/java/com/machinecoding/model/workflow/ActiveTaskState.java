package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActiveTaskState {

	private String taskId;
	private TaskType type;
	/** Zero-based index into DATA_ENTRY steps. */
	@Builder.Default
	private int currentStepIndex = 0;
	/** Partial values keyed by step id (SAVE without finishing). */
	@Builder.Default
	private Map<String, Map<String, Object>> stepDrafts = new HashMap<>();
}
