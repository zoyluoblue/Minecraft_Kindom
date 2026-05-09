package com.zoyluo.kindom.data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CityData {
	public UUID id = UUID.randomUUID();
	public String name;
	public UUID kingdomId;
	public String worldKey;
	public int x;
	public int y;
	public int z;
	public int level = 1;
	public int coreHealth = 500;
	public int captureProgress = 0;
	public boolean capital = false;
	public int population = 0;
	public int wallLevel = 1;
	public int buildingCount = 0;
	public int barracksX;
	public int barracksY;
	public int barracksZ;
	public int warehouseLevel = 0;
	public int barracksLevel = 0;
	public int farmLevel = 0;
	public int arrowTowerLevel = 0;
	public int farmers = 0;
	public int engineers = 0;
	public String specialization = CitySpecialization.NONE.id();
	public String taskPolicy = CityTaskPolicy.BALANCED.id();
	public List<TrainingQueueEntry> trainingQueue = new ArrayList<>();

	public CityData(String name, UUID kingdomId, String worldKey, int x, int y, int z) {
		this.name = name;
		this.kingdomId = kingdomId;
		this.worldKey = worldKey;
		this.x = x;
		this.y = y;
		this.z = z;
		this.barracksX = x;
		this.barracksY = y;
		this.barracksZ = z;
	}

	public int radius() {
		return 50 + Math.max(0, wallLevel - 1) * 20;
	}

	public int maxHealth() {
		return switch (level) {
			case 2 -> 900;
			case 3 -> 1500;
			case 4 -> 2400;
			default -> 500;
		};
	}

	@SuppressWarnings("unused")
	private CityData() {
	}
}
