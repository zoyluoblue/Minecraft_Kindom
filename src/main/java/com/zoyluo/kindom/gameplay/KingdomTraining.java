package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.TrainingQueueEntry;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import com.zoyluo.kindom.entity.CitizenEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class KingdomTraining {
	private KingdomTraining() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KingdomTraining::tick);
	}

	private static void tick(MinecraftServer server) {
		KindomStore store = KindomStore.get();
		boolean changed = false;
		for (CityData city : store.cities) {
			if (city.trainingQueue == null || city.trainingQueue.isEmpty()) {
				continue;
			}
			TrainingQueueEntry entry = city.trainingQueue.getFirst();
			entry.remainingTicks--;
			if (entry.remainingTicks <= 0) {
				if (spawn(server, city, entry)) {
					city.trainingQueue.removeFirst();
					changed = true;
				} else {
					entry.remainingTicks = 200;
				}
			}
		}
		if (changed) {
			store.save();
		}
	}

	private static boolean spawn(MinecraftServer server, CityData city, TrainingQueueEntry entry) {
		ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(city.worldKey)));
		EntityType<? extends PathAwareEntity> entityType = unitType(entry.soldierType);
		if (world == null || entityType == null) {
			return false;
		}
		PathAwareEntity unit = entityType.create(world, SpawnReason.COMMAND);
		if (unit == null) {
			return false;
		}
		BlockPos pos = new BlockPos(city.barracksX, city.barracksY, city.barracksZ);
		if (unit instanceof AbstractKingdomSoldierEntity soldier) {
			soldier.setOwnership(city.kingdomId, city.id);
		} else if (unit instanceof CitizenEntity citizen) {
			citizen.setOwnership(city.kingdomId, city.id);
			if ("农民".equals(entry.soldierType)) {
				city.farmers++;
			} else if ("工兵".equals(entry.soldierType)) {
				city.engineers++;
			}
		}
		unit.refreshPositionAndAngles(pos.getX() + 0.5D, pos.getY() + 1, pos.getZ() + 0.5D, 0.0F, 0.0F);
		world.spawnEntity(unit);
		return true;
	}

	private static EntityType<? extends PathAwareEntity> unitType(String type) {
		return switch (type) {
			case "民兵" -> Kindom.MILITIA;
			case "剑士" -> Kindom.SWORDSMAN;
			case "弓兵" -> Kindom.ARCHER;
			case "农民" -> Kindom.FARMER;
			case "工兵" -> Kindom.ENGINEER;
			default -> null;
		};
	}
}
