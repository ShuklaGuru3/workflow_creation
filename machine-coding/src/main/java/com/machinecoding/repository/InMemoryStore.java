package com.machinecoding.repository;

import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Placeholder in-memory store for machine coding rounds.
 * Replace or extend based on the actual problem requirements.
 */
@Repository
public class InMemoryStore<K, V> {

	private final Map<K, V> store = new ConcurrentHashMap<>();

	public void save(K key, V value) {
		store.put(key, value);
	}

	public V findById(K key) {
		return store.get(key);
	}

	public Map<K, V> findAll() {
		return Map.copyOf(store);
	}

	public boolean delete(K key) {
		return store.remove(key) != null;
	}
}
