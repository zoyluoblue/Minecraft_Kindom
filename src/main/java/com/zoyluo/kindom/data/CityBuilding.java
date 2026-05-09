package com.zoyluo.kindom.data;

import java.util.Locale;

public enum CityBuilding {
	WALL("城墙", 4),
	WAREHOUSE("仓库", 3),
	BARRACKS("兵营", 3),
	FARM("农庄", 3),
	ARROW_TOWER("箭塔", 3);

	private final String displayName;
	private final int maxLevel;

	CityBuilding(String displayName, int maxLevel) {
		this.displayName = displayName;
		this.maxLevel = maxLevel;
	}

	public String displayName() {
		return displayName;
	}

	public int maxLevel() {
		return maxLevel;
	}

	public static CityBuilding parse(String name) {
		String normalized = name.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "_");
		return switch (normalized) {
			case "城墙", "wall" -> WALL;
			case "仓库", "warehouse" -> WAREHOUSE;
			case "兵营", "barracks" -> BARRACKS;
			case "农庄", "farm" -> FARM;
			case "箭塔", "arrow_tower", "arrowtower" -> ARROW_TOWER;
			default -> null;
		};
	}
}
