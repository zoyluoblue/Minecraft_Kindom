package com.zoyluo.kindom.data;

import java.util.Locale;

public enum CityTaskPolicy {
	BALANCED("balanced", "均衡发展"),
	PRODUCTION("production", "生产优先"),
	DEFENSE("defense", "防御优先"),
	REPAIR("repair", "修复优先");

	private final String id;
	private final String displayName;

	CityTaskPolicy(String id, String displayName) {
		this.id = id;
		this.displayName = displayName;
	}

	public String id() {
		return id;
	}

	public String displayName() {
		return displayName;
	}

	public static CityTaskPolicy from(String value) {
		if (value == null || value.isBlank()) {
			return BALANCED;
		}
		String normalized = value.trim().toLowerCase(Locale.ROOT);
		for (CityTaskPolicy policy : values()) {
			if (policy.id.equals(normalized) || policy.displayName.equals(value.trim())) {
				return policy;
			}
		}
		return BALANCED;
	}
}
