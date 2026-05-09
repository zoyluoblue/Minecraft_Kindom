package com.zoyluo.kindom.data;

import java.util.Locale;

public enum CitySpecialization {
	NONE("none", "未专精", "尚未选择发展方向。"),
	AGRICULTURE("agriculture", "农业城", "提高粮食产出和农民效率。"),
	MINING("mining", "矿业城", "提高石料、铁和魔晶产出。"),
	MILITARY("military", "军事城", "提高训练队列容量并缩短训练时间。"),
	TRADE("trade", "贸易城", "提高金币产出和资源上限。"),
	BORDER("border", "边防城", "提高箭塔伤害和守城范围。");

	private final String id;
	private final String displayName;
	private final String description;

	CitySpecialization(String id, String displayName, String description) {
		this.id = id;
		this.displayName = displayName;
		this.description = description;
	}

	public String id() {
		return id;
	}

	public String displayName() {
		return displayName;
	}

	public String description() {
		return description;
	}

	public static CitySpecialization from(String id) {
		if (id == null || id.isBlank()) {
			return NONE;
		}
		String normalized = id.toLowerCase(Locale.ROOT);
		for (CitySpecialization specialization : values()) {
			if (specialization.id.equals(normalized) || specialization.displayName.equals(id)) {
				return specialization;
			}
		}
		return NONE;
	}
}
