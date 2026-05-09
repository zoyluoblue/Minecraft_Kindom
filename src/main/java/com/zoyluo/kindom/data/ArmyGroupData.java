package com.zoyluo.kindom.data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ArmyGroupData {
	public UUID id = UUID.randomUUID();
	public String name;
	public UUID kingdomId;
	public UUID cityId;
	public List<UUID> units = new ArrayList<>();
	public String state = "驻守";
	public String targetWorldKey = "";
	public int targetX;
	public int targetY;
	public int targetZ;
	public UUID targetCityId;

	public ArmyGroupData(String name, UUID kingdomId, UUID cityId) {
		this.name = name;
		this.kingdomId = kingdomId;
		this.cityId = cityId;
	}

	@SuppressWarnings("unused")
	private ArmyGroupData() {
	}
}
