package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDefinition {

	private String id;
	private String name;
	private String entryTaskId;
	@Builder.Default
	private Map<String, TaskDefinition> tasks = new LinkedHashMap<>();
	private Instant createdAt;
}
