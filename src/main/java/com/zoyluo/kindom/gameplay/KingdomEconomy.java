package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.data.CitySpecialization;
import com.zoyluo.kindom.data.CityTaskPolicy;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.UUID;

public final class KingdomEconomy {
	private static final int PRODUCTION_INTERVAL_TICKS = 20 * 60 * 5;
	private static int ticksUntilProduction = PRODUCTION_INTERVAL_TICKS;

	private KingdomEconomy() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KingdomEconomy::tick);
	}

	private static void tick(MinecraftServer server) {
		ticksUntilProduction--;
		if (ticksUntilProduction > 0) {
			return;
		}
		ticksUntilProduction = PRODUCTION_INTERVAL_TICKS;

		KindomStore store = KindomStore.get();
		boolean changed = false;
		for (KingdomData kingdom : store.kingdoms) {
			if (kingdom.cities.isEmpty()) {
				continue;
			}
			int woodBase = 0;
			int stoneBase = 0;
			int ironBase = 0;
			int foodBase = 0;
			int coinBase = 0;
			int crystalBase = 0;
			int upkeepFood = 0;
			kingdom.lastEconomyReport.clear();
			for (var cityId : kingdom.cities) {
				var city = store.cityById(cityId);
				if (city.isEmpty()) {
					continue;
				}
				CityTaskPolicy policy = CityTaskPolicy.from(city.get().taskPolicy);
				CitySpecialization specialization = CitySpecialization.from(city.get().specialization);
				double productionMultiplier = productionMultiplier(policy);
				int cityWood = scale(8 + city.get().engineers * 2 + Math.max(0, city.get().warehouseLevel - 1) * 2, productionMultiplier);
				int cityStone = scale(6 + city.get().engineers * 3 + city.get().wallLevel * 2 + city.get().arrowTowerLevel, productionMultiplier);
				int cityIron = scale(city.get().engineers + (city.get().barracksLevel >= 2 ? 1 : 0) + (city.get().warehouseLevel >= 3 ? 1 : 0), productionMultiplier);
				int cityFood = scale(12 + (city.get().farmLevel - 1) * 8 + city.get().farmers * 6, productionMultiplier);
				int cityCoin = scale(3 + Math.max(0, city.get().warehouseLevel - 1) + (city.get().level >= 3 ? 1 : 0), productionMultiplier);
				int cityCrystal = 0;
				switch (specialization) {
					case AGRICULTURE -> cityFood += 18 + city.get().farmers * 3;
					case MINING -> {
						cityStone += 14;
						cityIron += 2;
						if (city.get().level >= 2) {
							cityCrystal += 1;
						}
					}
					case TRADE -> cityCoin += 12;
					case BORDER -> cityStone += 4;
					case MILITARY, NONE -> {
					}
				}
				if (city.get().level >= 3 && city.get().arrowTowerLevel >= 3) {
					cityCrystal += policy == CityTaskPolicy.PRODUCTION ? 2 : 1;
				}
				int cityUpkeep = Math.max(0, city.get().population / 3 + city.get().farmers + city.get().engineers - city.get().farmLevel * 2);
				woodBase += cityWood;
				stoneBase += cityStone;
				ironBase += cityIron;
				foodBase += cityFood;
				coinBase += cityCoin;
				crystalBase += cityCrystal;
				upkeepFood += cityUpkeep;
				kingdom.lastEconomyReport.add(city.get().name + "：" + specialization.displayName() + "，木材 " + signed(cityWood) + "，石料 " + signed(cityStone) + "，铁 " + signed(cityIron) + "，粮食 " + signed(cityFood) + "，金币 " + signed(cityCoin) + "，魔晶 " + signed(cityCrystal) + "，维护粮食 " + signed(-cityUpkeep));
				if (city.get().engineers > 0 && city.get().coreHealth < city.get().maxHealth()) {
					int repair = city.get().engineers * (policy == CityTaskPolicy.REPAIR ? 25 : 10);
					city.get().coreHealth = Math.min(city.get().maxHealth(), city.get().coreHealth + repair);
					kingdom.lastEconomyReport.add(city.get().name + "：工兵自动修复核心 +" + repair);
					changed = true;
				}
			}
			if (!kingdom.lastEconomyReport.isEmpty()) {
				changed = true;
			}
			int wood = kingdom.add(KingdomResource.WOOD, woodBase);
			int stone = kingdom.add(KingdomResource.STONE, stoneBase);
			int iron = kingdom.add(KingdomResource.IRON, ironBase);
			int food = kingdom.add(KingdomResource.FOOD, foodBase - upkeepFood);
			int coin = kingdom.add(KingdomResource.COIN, coinBase);
			int crystal = kingdom.add(KingdomResource.CRYSTAL, crystalBase);
			if (wood != 0 || stone != 0 || iron != 0 || food != 0 || coin != 0 || crystal != 0) {
				changed = true;
				notifyMembers(server, kingdom, wood, stone, iron, food, coin, crystal);
			}
		}
		if (changed) {
			store.save();
		}
	}

	private static double productionMultiplier(CityTaskPolicy policy) {
		return switch (policy) {
			case PRODUCTION -> 1.2D;
			case DEFENSE -> 0.9D;
			case REPAIR -> 0.85D;
			case BALANCED -> 1.0D;
		};
	}

	private static int scale(int value, double multiplier) {
		return Math.max(0, (int) Math.floor(value * multiplier));
	}

	private static void notifyMembers(MinecraftServer server, KingdomData kingdom, int wood, int stone, int iron, int food, int coin, int crystal) {
		String message = "王国产出：木材 " + signed(wood) + "，石料 " + signed(stone) + "，铁 " + signed(iron) + "，粮食 " + signed(food) + "，金币 " + signed(coin)
				+ "，魔晶 " + signed(crystal) + "。资源上限：" + kingdom.resourceCap();
		for (UUID memberId : kingdom.members.keySet()) {
			ServerPlayerEntity member = server.getPlayerManager().getPlayer(memberId);
			if (member != null) {
				member.sendMessage(Text.literal(message), false);
			}
		}
	}

	private static String signed(int value) {
		return value > 0 ? "+" + value : Integer.toString(value);
	}
}
