package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CitySpecialization;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;

import java.util.List;

public enum KingdomTask {
	FIRST_BRANCH("first_branch", "建立第一座分城", "拥有至少 2 座城池", KingdomResource.WOOD, 180, KingdomResource.STONE, 220),
	WORKER_BASE("worker_base", "组织生产队伍", "农民和工兵合计达到 4 人", KingdomResource.FOOD, 180, KingdomResource.WOOD, 120),
	DEFENSE_LINE("defense_line", "完成基础防线", "任意城池拥有 2 级城墙和 2 级箭塔", KingdomResource.STONE, 260, KingdomResource.IRON, 24),
	MILITARY_READY("military_ready", "整备兵营", "任意城池拥有 2 级兵营，且训练队列容量至少 6", KingdomResource.IRON, 30, KingdomResource.COIN, 120),
	SCOUT_NETWORK("scout_network", "建立侦察网络", "同一世界已记录至少 3 座其他城池", KingdomResource.COIN, 180, KingdomResource.CRYSTAL, 2);

	private final String id;
	private final String title;
	private final String description;
	private final KingdomResource firstResource;
	private final int firstAmount;
	private final KingdomResource secondResource;
	private final int secondAmount;

	KingdomTask(String id, String title, String description, KingdomResource firstResource, int firstAmount, KingdomResource secondResource, int secondAmount) {
		this.id = id;
		this.title = title;
		this.description = description;
		this.firstResource = firstResource;
		this.firstAmount = firstAmount;
		this.secondResource = secondResource;
		this.secondAmount = secondAmount;
	}

	public String id() {
		return id;
	}

	public String title() {
		return title;
	}

	public String description() {
		return description;
	}

	public String rewardText() {
		return firstResource.displayName() + " +" + firstAmount + "，" + secondResource.displayName() + " +" + secondAmount;
	}

	public boolean completed(KingdomData kingdom) {
		return kingdom.completedTasks != null && kingdom.completedTasks.contains(id);
	}

	public boolean canClaim(KingdomData kingdom) {
		return !completed(kingdom) && progress(kingdom) >= required();
	}

	public int progress(KingdomData kingdom) {
		KindomStore store = KindomStore.get();
		List<CityData> ownedCities = store.cities.stream()
				.filter(city -> city.kingdomId.equals(kingdom.id))
				.toList();
		return switch (this) {
			case FIRST_BRANCH -> ownedCities.size();
			case WORKER_BASE -> ownedCities.stream().mapToInt(city -> city.farmers + city.engineers).sum();
			case DEFENSE_LINE -> ownedCities.stream().anyMatch(city -> city.wallLevel >= 2 && city.arrowTowerLevel >= 2) ? 1 : 0;
			case MILITARY_READY -> ownedCities.stream().anyMatch(city -> city.barracksLevel >= 2 && CityOperations.trainingQueueLimit(city) >= 6) ? 1 : 0;
			case SCOUT_NETWORK -> scoutNetworkProgress(ownedCities, store);
		};
	}

	public int required() {
		return switch (this) {
			case FIRST_BRANCH -> 2;
			case WORKER_BASE -> 4;
			case DEFENSE_LINE, MILITARY_READY -> 1;
			case SCOUT_NETWORK -> 3;
		};
	}

	public String progressText(KingdomData kingdom) {
		int progress = Math.min(progress(kingdom), required());
		return progress + "/" + required();
	}

	public String claim(KingdomData kingdom) {
		if (!canClaim(kingdom)) {
			return completed(kingdom) ? title + " 已领取。" : title + " 还未完成：" + progressText(kingdom);
		}
		kingdom.add(firstResource, firstAmount);
		kingdom.add(secondResource, secondAmount);
		kingdom.completedTasks.add(id);
		KindomStore.get().save();
		return "已领取任务奖励：" + title + "，" + rewardText() + "。";
	}

	private static int scoutNetworkProgress(List<CityData> ownedCities, KindomStore store) {
		if (ownedCities.isEmpty()) {
			return 0;
		}
		return (int) store.cities.stream()
				.filter(city -> ownedCities.stream().anyMatch(owned -> owned.worldKey.equals(city.worldKey)))
				.filter(city -> ownedCities.stream().noneMatch(owned -> owned.id.equals(city.id)))
				.count();
	}
}
