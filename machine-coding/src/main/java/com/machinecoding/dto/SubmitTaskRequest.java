package com.machinecoding.dto;

import com.machinecoding.model.workflow.SubmitMode;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

@Data
public class SubmitTaskRequest {

	private SubmitMode mode;
	private Map<String, Object> data = new HashMap<>();
}
