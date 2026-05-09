package com.zoyluo.kindom.data;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class KingdomData {
	public static final int BASE_RESOURCE_CAP = 1000;
	public static final int RESOURCE_CAP_PER_CITY = 500;
	public static final int RESOURCE_CAP_PER_LEVEL = 1000;

	public UUID id = UUID.randomUUID();
	public String name;
	public UUID king;
	public boolean npc = false;
	public int level = 1;
	public UUID capitalCityId;
	public int storageBonus = 0;
	public Map<UUID, KingdomRole> members = new HashMap<>();
	public List<UUID> cities = new ArrayList<>();
	public List<String> lastEconomyReport = new ArrayList<>();
	public List<String> completedTasks = new ArrayList<>();
	public EnumMap<KingdomResource, Integer> resources = new EnumMap<>(KingdomResource.class);

	public KingdomData(String name, UUID king) {
		this.name = name;
		this.king = king;
		this.members.put(king, KingdomRole.KING);
		for (KingdomResource resource : KingdomResource.values()) {
			this.resources.put(resource, 0);
		}
	}

	public boolean hasMember(UUID playerId) {
		return members.containsKey(playerId);
	}

	public boolean canManage(UUID playerId) {
		KingdomRole role = members.get(playerId);
		return role == KingdomRole.KING || role == KingdomRole.LORD || role == KingdomRole.GENERAL || role == KingdomRole.BUILDER;
	}

	public int get(KingdomResource resource) {
		return resources.getOrDefault(resource, 0);
	}

	public int resourceCap() {
		return BASE_RESOURCE_CAP + Math.max(1, cities.size()) * RESOURCE_CAP_PER_CITY + Math.max(0, level - 1) * RESOURCE_CAP_PER_LEVEL + storageBonus;
	}

	public int add(KingdomResource resource, int amount) {
		int before = get(resource);
		int after = Math.max(0, Math.min(resourceCap(), before + amount));
		resources.put(resource, after);
		return after - before;
	}

	@SuppressWarnings("unused")
	private KingdomData() {
	}
}
