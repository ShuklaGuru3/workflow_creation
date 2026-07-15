package com.machinecoding.dto;

import com.machinecoding.model.workflow.TaskDefinition;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
public class CreateWorkflowRequest {

	private String name;
	private String entryTaskId;
	private Map<String, TaskDefinition> tasks = new LinkedHashMap<>();
}
