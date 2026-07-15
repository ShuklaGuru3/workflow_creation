package com.machinecoding.repository;

import com.machinecoding.model.workflow.WorkflowDefinition;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class WorkflowDefinitionRepository {

	private final Map<String, WorkflowDefinition> store = new ConcurrentHashMap<>();

	public WorkflowDefinition save(WorkflowDefinition definition) {
		store.put(definition.getId(), definition);
		return definition;
	}

	public Optional<WorkflowDefinition> findById(String id) {
		return Optional.ofNullable(store.get(id));
	}
}
