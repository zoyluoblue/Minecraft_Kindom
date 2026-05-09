package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.ArmyGroupData;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.data.WarData;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class KingdomNpcThreats {
	private static final int SET_BLOCK_FLAGS = Block.NOTIFY_ALL;
	private static final int RAID_INTERVAL_TICKS = 20 * 60 * 12;
	private static final int SIEGE_INTERVAL_TICKS = 20 * 5;
	private static final int MIN_RAID_DISTANCE = 180;
	private static final int RAID_DISTANCE_VARIANCE = 120;
	private static final Random RANDOM = new Random();
	private static int raidTicks = RAID_INTERVAL_TICKS;
	private static int siegeTicks = SIEGE_INTERVAL_TICKS;

	private KingdomNpcThreats() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KingdomNpcThreats::tick);
	}

	private static void tick(MinecraftServer server) {
		processSieges(server);
		raidTicks--;
		if (raidTicks > 0) {
			return;
		}
		raidTicks = RAID_INTERVAL_TICKS;
		if (RANDOM.nextDouble() > 0.35D) {
			return;
		}
		spawnNpcRaid(server);
	}

	private static void spawnNpcRaid(MinecraftServer server) {
		KindomStore store = KindomStore.get();
		List<KingdomData> playerKingdoms = store.kingdoms.stream().filter(kingdom -> !kingdom.npc && !kingdom.cities.isEmpty()).toList();
		if (playerKingdoms.isEmpty()) {
			return;
		}
		long npcCount = store.kingdoms.stream().filter(kingdom -> kingdom.npc).count();
		if (npcCount >= 4) {
			return;
		}
		KingdomData targetKingdom = playerKingdoms.get(RANDOM.nextInt(playerKingdoms.size()));
		CityData targetCity = targetKingdom.cities.stream()
				.map(store::cityById)
				.filter(java.util.Optional::isPresent)
				.map(java.util.Optional::get)
				.findFirst()
				.orElse(null);
		if (targetCity == null) {
			return;
		}
		ServerWorld world = server.getWorld(World.OVERWORLD);
		if (world == null || !world.getRegistryKey().getValue().toString().equals(targetCity.worldKey)) {
			return;
		}
		if (!hasNearbyPlayer(world, targetCity, 192)) {
			return;
		}
		NpcThreatProfile profile = selectProfile(targetCity);
		BlockPos corePos = findNpcCityPos(world, targetCity, profile.cityRadius());
		if (corePos == null) {
			return;
		}

		KingdomData npc = new KingdomData(profile.namePrefix() + (npcCount + 1), UUID.randomUUID());
		npc.npc = true;
		npc.level = profile.level();
		npc.add(KingdomResource.WOOD, profile.wood());
		npc.add(KingdomResource.STONE, profile.stone());
		npc.add(KingdomResource.IRON, profile.iron());
		npc.add(KingdomResource.FOOD, profile.food());
		npc.add(KingdomResource.COIN, profile.coin());
		store.kingdoms.add(npc);

		buildNpcCity(world, corePos, profile);
		CityData npcCity = new CityData(npc.name + "营地", npc.id, world.getRegistryKey().getValue().toString(), corePos.getX(), corePos.getY(), corePos.getZ());
		npcCity.capital = true;
		npcCity.level = profile.level();
		npcCity.population = profile.population();
		npcCity.buildingCount = profile.buildings();
		npcCity.wallLevel = profile.level();
		npcCity.warehouseLevel = Math.max(0, profile.level() - 1);
		npcCity.barracksLevel = profile.level();
		npcCity.farmLevel = Math.max(0, profile.level() - 1);
		npcCity.arrowTowerLevel = profile.level() >= 2 ? profile.level() - 1 : 0;
		store.cities.add(npcCity);
		npc.cities.add(npcCity.id);
		npc.capitalCityId = npcCity.id;

		ArmyGroupData group = new ArmyGroupData("袭击编队", npc.id, npcCity.id);
		group.state = "进攻";
		group.targetWorldKey = targetCity.worldKey;
		group.targetX = targetCity.x;
		group.targetY = targetCity.y;
		group.targetZ = targetCity.z;
		group.targetCityId = targetCity.id;
		spawnRaidSoldiers(world, npc, npcCity, group, profile.soldiers());
		store.armyGroups.add(group);

		long now = System.currentTimeMillis();
		WarData war = new WarData(npc.id, targetKingdom.id, now);
		war.startsAtMillis = now + profile.prepareMinutes() * 60L * 1000L;
		war.endsAtMillis = war.startsAtMillis + profile.warMinutes() * 60L * 1000L;
		store.wars.add(war);
		store.save();
		server.getPlayerManager().broadcast(Text.literal(npc.name + " 在边境建立" + profile.displayName() + "，预估兵力 " + profile.soldiers() + "，准备进攻 " + targetKingdom.name + "。" + profile.prepareMinutes() + " 分钟后进入战争期。"), false);
	}

	private static NpcThreatProfile selectProfile(CityData targetCity) {
		if (targetCity.level >= 3 && RANDOM.nextDouble() < 0.45D) {
			return new NpcThreatProfile("流亡王城", "大型王城", 3, 32, 12, 10, 7, 9, 1800, 1800, 320, 1200, 900, 3, 60);
		}
		if (targetCity.level >= 2 || RANDOM.nextDouble() < 0.5D) {
			return new NpcThreatProfile("边境城寨", "中型城寨", 2, 24, 8, 7, 5, 6, 1200, 1200, 220, 800, 520, 2, 50);
		}
		return new NpcThreatProfile("流亡营地", "小型据点", 1, 14, 5, 4, 3, 4, 800, 800, 120, 500, 300, 2, 40);
	}

	private static void processSieges(MinecraftServer server) {
		siegeTicks--;
		if (siegeTicks > 0) {
			return;
		}
		siegeTicks = SIEGE_INTERVAL_TICKS;
		KindomStore store = KindomStore.get();
		long now = System.currentTimeMillis();
		boolean changed = false;
		for (ArmyGroupData group : new ArrayList<>(store.armyGroups)) {
			if (!"进攻".equals(group.state) || group.targetCityId == null) {
				continue;
			}
			KingdomData attacker = store.kingdomById(group.kingdomId).orElse(null);
			CityData targetCity = store.cityById(group.targetCityId).orElse(null);
			if (attacker == null || targetCity == null || !attacker.npc) {
				continue;
			}
			WarData war = store.wars.stream()
					.filter(candidate -> candidate.between(attacker.id, targetCity.kingdomId) && candidate.isActive(now))
					.findFirst()
					.orElse(null);
			if (war == null) {
				continue;
			}
			ServerWorld world = server.getWorld(World.OVERWORLD);
			if (world == null || !world.getRegistryKey().getValue().toString().equals(targetCity.worldKey)) {
				continue;
			}
			if (!hasNearbyPlayer(world, targetCity, 160)) {
				continue;
			}
			ensureRaidersNearTarget(world, attacker, targetCity, group);
			Box coreArea = new Box(targetCity.x - 12, targetCity.y - 6, targetCity.z - 12, targetCity.x + 12, targetCity.y + 8, targetCity.z + 12);
			int attackers = world.getEntitiesByClass(AbstractKingdomSoldierEntity.class, coreArea, soldier -> attacker.id.equals(soldier.getKingdomId())).size();
			if (attackers <= 0) {
				continue;
			}
			int damage = Math.min(80, attackers * 8);
			targetCity.coreHealth = Math.max(0, targetCity.coreHealth - damage);
			targetCity.captureProgress = Math.min(100, 100 - targetCity.coreHealth * 100 / targetCity.maxHealth());
			changed = true;
			if (targetCity.coreHealth == 0) {
				captureCity(server, store, attacker, targetCity, war);
			}
		}
		if (changed) {
			store.save();
		}
	}

	private static void captureCity(MinecraftServer server, KindomStore store, KingdomData attacker, CityData city, WarData war) {
		UUID oldOwnerId = city.kingdomId;
		store.kingdomById(oldOwnerId).ifPresent(oldOwner -> {
			oldOwner.cities.remove(city.id);
			if (city.id.equals(oldOwner.capitalCityId)) {
				oldOwner.capitalCityId = oldOwner.cities.isEmpty() ? null : oldOwner.cities.getFirst();
			}
		});
		city.kingdomId = attacker.id;
		city.coreHealth = city.maxHealth();
		city.captureProgress = 0;
		if (!attacker.cities.contains(city.id)) {
			attacker.cities.add(city.id);
		}
		store.recalculateStorageBonuses();
		war.attackerCaptures++;
		server.getPlayerManager().broadcast(Text.literal(attacker.name + " 占领了城池 " + city.name + "。"), false);
	}

	private static BlockPos findNpcCityPos(ServerWorld world, CityData targetCity, int cityRadius) {
		for (int attempt = 0; attempt < 12; attempt++) {
			double angle = RANDOM.nextDouble() * Math.PI * 2.0D;
			int distance = targetCity.radius() + cityRadius + MIN_RAID_DISTANCE + RANDOM.nextInt(RAID_DISTANCE_VARIANCE);
			int x = targetCity.x + (int) Math.round(Math.cos(angle) * distance);
			int z = targetCity.z + (int) Math.round(Math.sin(angle) * distance);
			int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos pos = new BlockPos(x, y, z);
			if (!overlapsCity(world, pos, cityRadius)) {
				return pos;
			}
		}
		return null;
	}

	private static boolean overlapsCity(ServerWorld world, BlockPos pos, int radius) {
		String worldKey = world.getRegistryKey().getValue().toString();
		for (CityData city : KindomStore.get().cities) {
			if (!worldKey.equals(city.worldKey)) {
				continue;
			}
			long dx = pos.getX() - city.x;
			long dz = pos.getZ() - city.z;
			long minDistance = (long) radius + city.radius() + 16L;
			if (dx * dx + dz * dz <= minDistance * minDistance) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasNearbyPlayer(ServerWorld world, CityData city, int range) {
		Box area = new Box(city.x - range, world.getBottomY(), city.z - range, city.x + range, world.getBottomY() + 512.0D, city.z + range);
		return !world.getPlayers(player -> !player.isSpectator() && area.contains(player.getPos())).isEmpty();
	}

	private static void ensureRaidersNearTarget(ServerWorld world, KingdomData npc, CityData targetCity, ArmyGroupData group) {
		Box targetArea = new Box(targetCity.x - 80, targetCity.y - 32, targetCity.z - 80, targetCity.x + 80, targetCity.y + 64, targetCity.z + 80);
		int existing = world.getEntitiesByClass(AbstractKingdomSoldierEntity.class, targetArea, soldier -> npc.id.equals(soldier.getKingdomId())).size();
		int targetCount = Math.min(9, 4 + targetCity.level);
		if (existing >= targetCount) {
			return;
		}
		for (int i = 0; i < targetCount - existing; i++) {
			EntityType<? extends AbstractKingdomSoldierEntity> type = i % 3 == 0 ? Kindom.SWORDSMAN : Kindom.MILITIA;
			AbstractKingdomSoldierEntity soldier = type.create(world, SpawnReason.COMMAND);
			if (soldier == null) {
				continue;
			}
			int x = targetCity.x - 6 + i * 4;
			int z = targetCity.z + targetCity.radius() + 4;
			int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			soldier.setOwnership(npc.id, null);
			soldier.refreshPositionAndAngles(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
			world.spawnEntity(soldier);
			group.units.add(soldier.getUuid());
		}
	}

	private static void buildNpcCity(ServerWorld world, BlockPos corePos, NpcThreatProfile profile) {
		BlockPos ground = corePos.down();
		int radius = profile.cityRadius();
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				BlockPos pos = ground.add(x, 0, z);
				boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
				boolean gate = z == radius && Math.abs(x) <= 2;
				clearColumn(world, pos.up(), profile.level() >= 3 ? 9 : 6);
				fillDown(world, pos, edge ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT);
				if (edge && !gate) {
					world.setBlockState(pos.up(), profile.level() >= 2 ? Blocks.COBBLESTONE_WALL.getDefaultState() : Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
					if (profile.level() >= 3) {
						world.setBlockState(pos.up(2), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		buildNpcHall(world, corePos.add(-radius / 2, 0, -radius / 3), profile.level());
		buildNpcHall(world, corePos.add(radius / 2, 0, -radius / 3), profile.level());
		if (profile.level() >= 2) {
			buildNpcTower(world, corePos.add(-radius + 3, 0, -radius + 3), profile.level());
			buildNpcTower(world, corePos.add(radius - 3, 0, -radius + 3), profile.level());
		}
		if (profile.level() >= 3) {
			buildNpcTower(world, corePos.add(-radius + 3, 0, radius - 3), profile.level());
			buildNpcTower(world, corePos.add(radius - 3, 0, radius - 3), profile.level());
		}
		world.setBlockState(corePos, Kindom.CITY_CORE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(corePos.add(2, -1, 2), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(corePos.add(-2, 0, -2), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildNpcHall(ServerWorld world, BlockPos origin, int level) {
		int halfX = 3 + level;
		int halfZ = 2 + level;
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Blocks.COBBLESTONE);
				boolean wall = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				boolean doorway = z == halfZ && Math.abs(x) <= 1;
				for (int y = 0; y <= 3 + level; y++) {
					if (wall && !(doorway && y <= 2)) {
						world.setBlockState(origin.add(x, y, z), y == 0 ? Blocks.COBBLESTONE.getDefaultState() : Blocks.SPRUCE_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
					} else {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
				world.setBlockState(origin.add(x, 4 + level, z), Blocks.DARK_OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin.add(0, 0, 0), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildNpcTower(ServerWorld world, BlockPos origin, int level) {
		int radius = 2;
		int height = 5 + level * 2;
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Blocks.STONE_BRICKS);
				boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
				for (int y = 0; y <= height; y++) {
					if (edge) {
						world.setBlockState(origin.add(x, y, z), y < 3 ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.SPRUCE_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
					} else {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(0, height, 0), Blocks.DISPENSER.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void spawnRaidSoldiers(ServerWorld world, KingdomData npc, CityData npcCity, ArmyGroupData group, int amount) {
		for (int index = 0; index < amount; index++) {
			EntityType<? extends AbstractKingdomSoldierEntity> type = switch (index % 5) {
				case 0, 1 -> Kindom.MILITIA;
				case 2, 3 -> Kindom.SWORDSMAN;
				default -> Kindom.ARCHER;
			};
			AbstractKingdomSoldierEntity soldier = type.create(world, SpawnReason.COMMAND);
			if (soldier == null) {
				continue;
			}
			soldier.setOwnership(npc.id, npcCity.id);
			soldier.refreshPositionAndAngles(npcCity.x + 0.5D + index % 3, npcCity.y, npcCity.z + 0.5D + index / 3, 0.0F, 0.0F);
			world.spawnEntity(soldier);
			group.units.add(soldier.getUuid());
		}
	}

	private static void fillDown(ServerWorld world, BlockPos pos, Block block) {
		world.setBlockState(pos, block.getDefaultState(), SET_BLOCK_FLAGS);
		BlockPos cursor = pos.down();
		while (cursor.getY() > world.getBottomY()) {
			BlockState state = world.getBlockState(cursor);
			if (!state.isAir() && state.getFluidState().isEmpty() && state.isSideSolidFullSquare(world, cursor, Direction.UP)) {
				return;
			}
			world.setBlockState(cursor, block.getDefaultState(), SET_BLOCK_FLAGS);
			cursor = cursor.down();
		}
	}

	private static void clearColumn(ServerWorld world, BlockPos pos, int height) {
		for (int y = 0; y <= height; y++) {
			world.setBlockState(pos.up(y), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private record NpcThreatProfile(
			String namePrefix,
			String displayName,
			int level,
			int cityRadius,
			int soldiers,
			int population,
			int buildings,
			int prepareMinutes,
			int wood,
			int stone,
			int iron,
			int food,
			int coin,
			int threatLevel,
			int warMinutes
	) {
	}
}
