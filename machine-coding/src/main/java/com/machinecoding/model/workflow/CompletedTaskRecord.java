package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompletedTaskRecord {

	private String taskId;
	private TaskType type;
	private Instant completedAt;
	/** DATA_ENTRY outputs and BRANCHING chosen next, when applicable. */
	private Map<String, Object> output;
}
