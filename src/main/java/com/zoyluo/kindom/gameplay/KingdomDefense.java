package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CityLayout;
import com.zoyluo.kindom.data.CitySpecialization;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class KingdomDefense {
	private static final int DEFENSE_INTERVAL_TICKS = 10;
	private static final int ALERT_INTERVAL_TICKS = 20 * 30;
	private static final int TOWER_COOLDOWN_TICKS = 55;
	private static final BlockPos[] ARROW_TOWER_OFFSETS = CityLayout.ARROW_TOWER_SOURCES;
	private static final Map<UUID, int[]> towerCooldowns = new HashMap<>();
	private static int defenseTicks = DEFENSE_INTERVAL_TICKS;
	private static int alertTicks = ALERT_INTERVAL_TICKS;

	private KingdomDefense() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KingdomDefense::tick);
	}

	private static void tick(MinecraftServer server) {
		defenseTicks--;
		alertTicks--;
		if (defenseTicks > 0) {
			return;
		}
		defenseTicks = DEFENSE_INTERVAL_TICKS;

		KindomStore store = KindomStore.get();
		Set<UUID> activeCities = new HashSet<>();
		for (CityData city : store.cities) {
			if (city.arrowTowerLevel <= 0) {
				continue;
			}
			activeCities.add(city.id);
			ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(city.worldKey)));
			if (world == null) {
				continue;
			}
			CitySpecialization specialization = CitySpecialization.from(city.specialization);
			int defendRadius = 22 + city.arrowTowerLevel * 6 + (specialization == CitySpecialization.BORDER ? 8 : 0);
			int damage = 1 + city.arrowTowerLevel + (specialization == CitySpecialization.BORDER ? 1 : 0);
			int attackedTowers = defendWithArrowTowers(world, store, city, defendRadius, damage);
			if (attackedTowers > 0 && alertTicks <= 0) {
				notifyMembers(server, store, city, attackedTowers);
			}
		}
		towerCooldowns.keySet().removeIf(id -> !activeCities.contains(id));
		if (alertTicks <= 0) {
			alertTicks = ALERT_INTERVAL_TICKS;
		}
	}

	private static int defendWithArrowTowers(ServerWorld world, KindomStore store, CityData city, int defendRadius, int damage) {
		int attackedTowers = 0;
		int[] cooldowns = towerCooldowns.computeIfAbsent(city.id, id -> new int[ARROW_TOWER_OFFSETS.length]);
		for (int i = 0; i < ARROW_TOWER_OFFSETS.length; i++) {
			if (cooldowns[i] > 0) {
				cooldowns[i] = Math.max(0, cooldowns[i] - DEFENSE_INTERVAL_TICKS);
				continue;
			}
			Vec3d towerPos = towerSource(city, i);
			Box area = new Box(
					towerPos.x - defendRadius, towerPos.y - 10, towerPos.z - defendRadius,
					towerPos.x + defendRadius, towerPos.y + 16, towerPos.z + defendRadius);
			Optional<LivingEntity> target = world.getEntitiesByClass(LivingEntity.class, area,
							entity -> entity.isAlive()
									&& isEnemy(store, city.kingdomId, entity)
									&& entity.squaredDistanceTo(towerPos) <= defendRadius * defendRadius
									&& hasLineOfSight(world, towerPos, entity))
					.stream()
					.min((first, second) -> Double.compare(first.squaredDistanceTo(towerPos), second.squaredDistanceTo(towerPos)));
			if (target.isPresent()) {
				target.get().damage(world, world.getDamageSources().generic(), (float) damage);
				cooldowns[i] = TOWER_COOLDOWN_TICKS;
				attackedTowers++;
			}
		}
		return attackedTowers;
	}

	private static Vec3d towerSource(CityData city, int towerIndex) {
		BlockPos offset = ARROW_TOWER_OFFSETS[towerIndex];
		return new Vec3d(city.x + offset.getX() + 0.5D, city.y + offset.getY() + 0.5D, city.z + offset.getZ() + 0.5D);
	}

	private static boolean hasLineOfSight(ServerWorld world, Vec3d towerPos, LivingEntity target) {
		Vec3d targetPos = target.getEyePos();
		HitResult hit = world.raycast(new RaycastContext(
				towerPos,
				targetPos,
				RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE,
				target));
		return hit.getType() == HitResult.Type.MISS;
	}

	private static boolean isEnemy(KindomStore store, UUID defenderKingdomId, LivingEntity target) {
		if (target instanceof AbstractKingdomSoldierEntity soldier) {
			return store.areEnemies(defenderKingdomId, soldier.getKingdomId());
		}
		if (target instanceof PlayerEntity player) {
			if (player.isCreative() || player.isSpectator()) {
				return false;
			}
			Optional<KingdomData> playerKingdom = store.kingdomOfPlayer(player.getUuid());
			return playerKingdom.isPresent() && store.areEnemies(defenderKingdomId, playerKingdom.get().id);
		}
		return false;
	}

	private static void notifyMembers(MinecraftServer server, KindomStore store, CityData city, int attackedTowers) {
		Optional<KingdomData> kingdom = store.kingdomById(city.kingdomId);
		if (kingdom.isEmpty()) {
			return;
		}
		for (UUID memberId : kingdom.get().members.keySet()) {
			ServerPlayerEntity member = server.getPlayerManager().getPlayer(memberId);
			if (member != null) {
				member.sendMessage(Text.literal("城池 " + city.name + " 的 " + attackedTowers + " 座箭塔发现可见敌人，正在分塔防御。"), false);
			}
		}
	}
}
