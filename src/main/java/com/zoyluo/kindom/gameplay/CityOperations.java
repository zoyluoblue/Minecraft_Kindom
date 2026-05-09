package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CitySpecialization;
import com.zoyluo.kindom.data.CityTaskPolicy;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.data.TrainingQueueEntry;
import com.zoyluo.kindom.entity.KingdomEntityEquipment;
import com.zoyluo.kindom.generation.CityUpgradeBuilder;
import com.zoyluo.kindom.generation.KindomCityGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LadderBlock;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;

import java.util.Locale;

public final class CityOperations {
	private static final int SET_BLOCK_FLAGS = Block.NOTIFY_ALL;
	private static final int NEW_CITY_RADIUS = 50;
	private static final int FOUND_CITY_WOOD = 300;
	private static final int FOUND_CITY_STONE = 500;
	private static final int FOUND_CITY_FOOD = 150;
	private static final int FOUND_CITY_COIN = 120;

	private CityOperations() {
	}

	public static OperationResult upgrade(ServerPlayerEntity player, CityData city, KingdomData kingdom, CityBuilding building, boolean checkManagement) {
		if (checkManagement && !player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以升级城池建筑。");
		}
		int currentLevel = buildingLevel(city, building);
		if (currentLevel >= building.maxLevel()) {
			return OperationResult.fail(building.displayName() + " 已达到最高等级。");
		}
		int nextLevel = currentLevel + 1;
		String prerequisiteError = prerequisiteError(city, building, nextLevel);
		if (prerequisiteError != null) {
			return OperationResult.fail(prerequisiteError);
		}
		CityUpgradeCost cost = CityUpgradeCost.of(building, nextLevel);
		if (!cost.canAfford(kingdom)) {
			return OperationResult.fail("资源不足，升级 " + building.displayName() + " 到 " + nextLevel + " 级需要：" + cost.describe());
		}
		cost.pay(kingdom);
		setBuildingLevel(city, kingdom, building, nextLevel);
		if (player.getWorld() instanceof ServerWorld serverWorld) {
			CityUpgradeBuilder.apply(serverWorld, city, building, nextLevel);
			KindomCityGenerator.placeBuildingSigns(serverWorld, city);
			KingdomEntityEquipment.refreshCityEntities(serverWorld, city.id);
		}
		KindomStore.get().save();
		return OperationResult.success("已升级 " + city.name + " 的 " + building.displayName() + " 到 " + nextLevel + " 级。");
	}

	public static OperationResult foundCityAtPlayerFacing(ServerPlayerEntity player, KingdomData kingdom, String name, boolean bypassManagement) {
		BlockPos corePos = player.getBlockPos().offset(player.getHorizontalFacing(), 2);
		return foundCityAt(player, kingdom, name, corePos, bypassManagement);
	}

	public static OperationResult foundCityFromCore(ServerPlayerEntity player, CityData sourceCity, KingdomData kingdom) {
		String name = nextBranchCityName(kingdom);
		if (!(player.getWorld() instanceof ServerWorld world)) {
			return OperationResult.fail("只能在服务器世界中建立分城。");
		}
		BlockPos corePos = findDirectedOutpostCorePos(player, world, sourceCity);
		if (corePos == null) {
			return OperationResult.fail("当前朝向没有找到适合建立分城的空地，请换个方向或清理城外空间。");
		}
		return foundCityAt(player, kingdom, name, corePos, false);
	}

	public static boolean canAffordFoundCity(KingdomData kingdom) {
		return kingdom.get(KingdomResource.WOOD) >= FOUND_CITY_WOOD
				&& kingdom.get(KingdomResource.STONE) >= FOUND_CITY_STONE
				&& kingdom.get(KingdomResource.FOOD) >= FOUND_CITY_FOOD
				&& kingdom.get(KingdomResource.COIN) >= FOUND_CITY_COIN;
	}

	public static String foundCityCostDescription() {
		return "木材 " + FOUND_CITY_WOOD + "，石料 " + FOUND_CITY_STONE + "，粮食 " + FOUND_CITY_FOOD + "，金币 " + FOUND_CITY_COIN;
	}

	public static OperationResult chooseSpecialization(ServerPlayerEntity player, CityData city, KingdomData kingdom, CitySpecialization specialization) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以选择城池专精。");
		}
		if (city.capital) {
			return OperationResult.fail("主城暂时不能选择分城专精，请在分城核心上操作。");
		}
		if (specialization == CitySpecialization.NONE) {
			return OperationResult.fail("请选择具体分城专精。");
		}
		CitySpecialization current = CitySpecialization.from(city.specialization);
		if (current != CitySpecialization.NONE) {
			return OperationResult.fail("这座城池已经是" + current.displayName() + "，当前版本不能免费重置专精。");
		}
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 120, 120, 0, 80, 80, 0)) {
			return OperationResult.fail("选择分城专精需要：木材 120，石料 120，粮食 80，金币 80。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 120, 120, 0, 80, 80, 0);
		}
		city.specialization = specialization.id();
		if (player.getWorld() instanceof ServerWorld world) {
			buildSpecializationOutpost(world, city, specialization);
		}
		KindomStore.get().save();
		return OperationResult.success(city.name + " 已选择专精：" + specialization.displayName() + "。");
	}

	public static OperationResult repairCore(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以修复主城核心。");
		}
		if (city.coreHealth >= city.maxHealth()) {
			return OperationResult.fail("主城核心已经满生命。");
		}
		int coin = Math.max(20, 70 - city.engineers * 5);
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 0, 120, 20, 0, coin, 0)) {
			return OperationResult.fail("修复主城核心需要：石料 120，铁 20，金币 " + coin + "。工兵越多，金币消耗越低。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 0, 120, 20, 0, coin, 0);
		}
		city.coreHealth = city.maxHealth();
		city.captureProgress = 0;
		KindomStore.get().save();
		return OperationResult.success("已修复 " + city.name + " 的主城核心。");
	}

	public static OperationResult repairWall(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以修复城墙。");
		}
		int coin = Math.max(30, 90 - city.engineers * 5);
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 0, 180, 20, 0, coin, 0)) {
			return OperationResult.fail("修复城墙需要：石料 180，铁 20，金币 " + coin + "。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 0, 180, 20, 0, coin, 0);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			CityUpgradeBuilder.apply(world, city, CityBuilding.WALL, city.wallLevel);
		}
		KindomStore.get().save();
		return OperationResult.success("已按当前等级修复 " + city.name + " 的城墙。");
	}

	public static OperationResult repairArrowTowers(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以修复箭塔。");
		}
		if (city.arrowTowerLevel <= 0) {
			return OperationResult.fail("这座城池还没有建造箭塔，请先在建筑管理页升级箭塔。");
		}
		int coin = Math.max(25, 80 - city.engineers * 5);
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 80, 140, 15, 0, coin, 0)) {
			return OperationResult.fail("修复箭塔需要：木材 80，石料 140，铁 15，金币 " + coin + "。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 80, 140, 15, 0, coin, 0);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			CityUpgradeBuilder.apply(world, city, CityBuilding.ARROW_TOWER, city.arrowTowerLevel);
		}
		KindomStore.get().save();
		return OperationResult.success("已按当前等级修复 " + city.name + " 的箭塔。");
	}

	public static OperationResult replaceBuildingSigns(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以补放建筑告示牌。");
		}
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 20, 0, 0, 0, 0, 0)) {
			return OperationResult.fail("补放建筑告示牌需要：木材 20。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 20, 0, 0, 0, 0, 0);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			KindomCityGenerator.placeBuildingSigns(world, city);
		}
		KindomStore.get().save();
		return OperationResult.success("已补放 " + city.name + " 的建筑告示牌。");
	}

	public static OperationResult clearHostiles(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以清理城内敌对生物。");
		}
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 0, 0, 0, 0, 60, 1)) {
			return OperationResult.fail("清理城内敌对生物需要：金币 60，魔晶 1。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 0, 0, 0, 0, 60, 1);
		}
		int cleared = 0;
		if (player.getWorld() instanceof ServerWorld world) {
			Box area = new Box(city.x - city.radius(), Math.max(world.getBottomY(), city.y - 64), city.z - city.radius(), city.x + city.radius(), city.y + 128, city.z + city.radius());
			for (HostileEntity hostile : world.getEntitiesByClass(HostileEntity.class, area, hostile -> hostile.canTakeDamage())) {
				hostile.discard();
				cleared++;
			}
		}
		KindomStore.get().save();
		return OperationResult.success("已清理 " + city.name + " 内敌对生物 " + cleared + " 个。");
	}

	public static OperationResult repairFoundation(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以修复主城地基。");
		}
		int coin = Math.max(25, 90 - city.engineers * 5);
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 80, 220, 0, 0, coin, 0)) {
			return OperationResult.fail("修复主城地基需要：木材 80，石料 220，金币 " + coin + "。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 80, 220, 0, 0, coin, 0);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			KindomCityGenerator.repairCityFoundation(world, city);
		}
		KindomStore.get().save();
		return OperationResult.success("已修复 " + city.name + " 的主城地基、外缘护坡和支撑。");
	}

	public static OperationResult repairRoads(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以重铺城内道路。");
		}
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 0, 90, 0, 0, 25, 0)) {
			return OperationResult.fail("重铺城内道路需要：石料 90，金币 25。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 0, 90, 0, 0, 25, 0);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			KindomCityGenerator.repairCityRoads(world, city);
		}
		KindomStore.get().save();
		return OperationResult.success("已重铺 " + city.name + " 的主干道路和中心广场。");
	}

	public static OperationResult repairGateRamp(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以重建城门引道。");
		}
		if (!player.isCreativeLevelTwoOp() && !canPay(kingdom, 40, 120, 0, 0, 35, 0)) {
			return OperationResult.fail("重建城门引道需要：木材 40，石料 120，金币 35。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			pay(kingdom, 40, 120, 0, 0, 35, 0);
		}
		if (player.getWorld() instanceof ServerWorld world) {
			KindomCityGenerator.repairCityGateRamp(world, city);
		}
		KindomStore.get().save();
		return OperationResult.success("已重建 " + city.name + " 南门外的石质引道。");
	}

	public static OperationResult auditCity(ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以检查城池结构。");
		}
		int missing = 0;
		if (player.getWorld() instanceof ServerWorld world) {
			missing = KindomCityGenerator.auditCity(world, city);
		}
		if (missing == 0) {
			return OperationResult.success(city.name + " 的主城核心、道路、城墙和关键建筑检查正常。");
		}
		return OperationResult.success(city.name + " 发现 " + missing + " 处可能缺失或被破坏的关键结构，建议修复地基、道路、城墙或箭塔。");
	}

	private static OperationResult foundCityAt(ServerPlayerEntity player, KingdomData kingdom, String name, BlockPos corePos, boolean bypassManagement) {
		if (!bypassManagement && !player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以建立分城。");
		}
		if (!(player.getWorld() instanceof ServerWorld world)) {
			return OperationResult.fail("只能在服务器世界中建立分城。");
		}
		KindomStore store = KindomStore.get();
		String finalName = sanitizeCityName(name);
		if (finalName.isBlank()) {
			finalName = nextBranchCityName(kingdom);
		}
		String lowerName = finalName.toLowerCase(Locale.ROOT);
		if (store.cities.stream().anyMatch(city -> city.name.toLowerCase(Locale.ROOT).equals(lowerName))) {
			return OperationResult.fail("城池名称已存在。");
		}
		if (overlapsExistingCity(store, world, corePos, NEW_CITY_RADIUS)) {
			return OperationResult.fail("这里距离已有城池太近，不能建立分城。");
		}
		if (!world.getBlockState(corePos).isAir()) {
			return OperationResult.fail("分城核心位置被方块占用，请换一个空地。");
		}
		if (!player.isCreativeLevelTwoOp() && !canAffordFoundCity(kingdom)) {
			return OperationResult.fail("建立分城需要：" + foundCityCostDescription() + "。");
		}
		if (!player.isCreativeLevelTwoOp()) {
			payFoundCity(kingdom);
		}

		buildOutpostPlatform(world, corePos);
		world.setBlockState(corePos, Kindom.CITY_CORE.getDefaultState(), SET_BLOCK_FLAGS);
		CityData city = new CityData(finalName, kingdom.id, world.getRegistryKey().getValue().toString(), corePos.getX(), corePos.getY(), corePos.getZ());
		city.capital = false;
		city.population = 0;
		city.buildingCount = 1;
		store.cities.add(city);
		kingdom.cities.add(city.id);
		store.save();
		return OperationResult.success("已建立分城：" + finalName + "，坐标：" + corePos.getX() + " " + corePos.getY() + " " + corePos.getZ());
	}

	private static BlockPos findDirectedOutpostCorePos(ServerPlayerEntity player, ServerWorld world, CityData sourceCity) {
		KindomStore store = KindomStore.get();
		Direction facing = player.getHorizontalFacing();
		int baseDistance = sourceCity.radius() + NEW_CITY_RADIUS + 16;
		for (int extra = 0; extra <= 160; extra += 16) {
			int distance = baseDistance + extra;
			int x = sourceCity.x + facing.getOffsetX() * distance;
			int z = sourceCity.z + facing.getOffsetZ() * distance;
			BlockPos corePos = surfaceCorePos(world, x, z);
			if (world.getBlockState(corePos).isAir() && !overlapsExistingCity(store, world, corePos, NEW_CITY_RADIUS)) {
				return corePos;
			}
		}
		return null;
	}

	private static BlockPos surfaceCorePos(ServerWorld world, int x, int z) {
		int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
		return new BlockPos(x, y, z);
	}

	private static boolean overlapsExistingCity(KindomStore store, ServerWorld world, BlockPos corePos, int radius) {
		String worldKey = world.getRegistryKey().getValue().toString();
		for (CityData city : store.cities) {
			if (!city.worldKey.equals(worldKey)) {
				continue;
			}
			long dx = corePos.getX() - city.x;
			long dz = corePos.getZ() - city.z;
			long minDistance = (long) city.radius() + radius;
			if (dx * dx + dz * dz <= minDistance * minDistance) {
				return true;
			}
		}
		return false;
	}

	private static String nextBranchCityName(KingdomData kingdom) {
		String baseName = kingdom.name + "分城";
		for (int index = 1; index < 1000; index++) {
			String name = baseName + index;
			String lowerName = name.toLowerCase(Locale.ROOT);
			boolean exists = KindomStore.get().cities.stream().anyMatch(city -> city.name.toLowerCase(Locale.ROOT).equals(lowerName));
			if (!exists) {
				return name;
			}
		}
		return baseName + System.currentTimeMillis();
	}

	private static String sanitizeCityName(String name) {
		return name == null ? "" : name.trim();
	}

	private static void payFoundCity(KingdomData kingdom) {
		kingdom.add(KingdomResource.WOOD, -FOUND_CITY_WOOD);
		kingdom.add(KingdomResource.STONE, -FOUND_CITY_STONE);
		kingdom.add(KingdomResource.FOOD, -FOUND_CITY_FOOD);
		kingdom.add(KingdomResource.COIN, -FOUND_CITY_COIN);
	}

	private static void buildOutpostPlatform(ServerWorld world, BlockPos corePos) {
		BlockPos ground = corePos.down();
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				BlockPos pos = ground.add(x, 0, z);
				world.setBlockState(pos, Math.abs(x) == 3 || Math.abs(z) == 3 ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
				if (!(x == 0 && z == 0)) {
					world.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void buildSpecializationOutpost(ServerWorld world, CityData city, CitySpecialization specialization) {
		BlockPos core = new BlockPos(city.x, city.y, city.z);
		switch (specialization) {
			case AGRICULTURE -> buildAgricultureSite(world, core.add(12, 0, 8));
			case MINING -> buildMiningSite(world, core.add(12, 0, -10));
			case MILITARY -> buildMilitarySite(world, core.add(-12, 0, -10));
			case TRADE -> buildTradeSite(world, core.add(-12, 0, 8));
			case BORDER -> buildBorderSite(world, core.add(16, 0, 0));
			case NONE -> {
			}
		}
		KindomCityGenerator.placeCustomSign(world, core.add(0, 1, 5), 0, specialization.displayName(), specialization.description());
	}

	private static void buildAgricultureSite(ServerWorld world, BlockPos origin) {
		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean edge = Math.abs(x) == 5 || Math.abs(z) == 5;
				clearColumn(world, ground.up(), 3);
				world.setBlockState(ground, edge ? Blocks.GRASS_BLOCK.getDefaultState() : Blocks.FARMLAND.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(ground.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (x == 0 && z == 0) {
					world.setBlockState(ground, Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
				} else {
					world.setBlockState(ground.up(), Blocks.WHEAT.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-4, 0, 0), Blocks.OAK_FENCE_GATE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(7, -1, 0), Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(7, 0, 0), Blocks.COMPOSTER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(8, 0, 0), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(-5, 0, 6), 0, "农业城", "粮食与牲畜");
	}

	private static void buildMiningSite(ServerWorld world, BlockPos origin) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				BlockPos ground = origin.add(x, -1, z);
				clearColumn(world, ground.up(), 4);
				world.setBlockState(ground, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 4 || Math.abs(z) == 4) {
					world.setBlockState(ground.up(), Blocks.COBBLESTONE_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int y = 0; y <= 3; y++) {
			world.setBlockState(origin.add(-2, y, -2), Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(2, y, -2), Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, 4, -2), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 0, -2), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, 1), Blocks.FURNACE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 1), Blocks.BLAST_FURNACE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 3), Blocks.IRON_ORE.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 5), 0, "矿业城", "石料与铁");
	}

	private static void buildMilitarySite(ServerWorld world, BlockPos origin) {
		for (int x = -5; x <= 5; x++) {
			for (int z = -3; z <= 3; z++) {
				BlockPos ground = origin.add(x, -1, z);
				clearColumn(world, ground.up(), 4);
				world.setBlockState(ground, Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
				boolean edge = Math.abs(x) == 5 || Math.abs(z) == 3;
				if (edge) {
					world.setBlockState(ground.up(), Blocks.SPRUCE_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x = -4; x <= 4; x += 4) {
			world.setBlockState(origin.add(x, -1, 4), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 0, 4), Blocks.TARGET.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-2, 0, 0), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 0), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 0), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 5), 0, "军事城", "训练与集结");
	}

	private static void buildTradeSite(ServerWorld world, BlockPos origin) {
		for (int x = -5; x <= 5; x++) {
			for (int z = -4; z <= 4; z++) {
				BlockPos ground = origin.add(x, -1, z);
				clearColumn(world, ground.up(), 4);
				world.setBlockState(ground, Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -4; x <= 4; x += 4) {
			world.setBlockState(origin.add(x, 0, -2), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 0, 2), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 2, 0), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 0, 0), Blocks.BELL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 3), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 5), 0, "贸易城", "金币与仓储");
	}

	private static void buildBorderSite(ServerWorld world, BlockPos origin) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				BlockPos ground = origin.add(x, -1, z);
				clearColumn(world, ground.up(), 9);
				world.setBlockState(ground, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
				if (edge) {
					for (int y = 0; y <= 7; y++) {
						world.setBlockState(origin.add(x, y, z), y < 4 ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.SPRUCE_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		for (int y = 0; y <= 6; y++) {
			world.setBlockState(origin.add(0, y, -2), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 7, 0), Blocks.DISPENSER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 7, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 5), 0, "边防城", "巡逻与箭塔");
	}

	private static void clearColumn(ServerWorld world, BlockPos pos, int height) {
		for (int y = 0; y <= height; y++) {
			BlockPos cursor = pos.up(y);
			if (world.getBlockEntity(cursor) == null) {
				world.setBlockState(cursor, Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	public static OperationResult queueTraining(ServerPlayerEntity player, CityData city, KingdomData kingdom, TrainingPlan plan, String sourceName) {
		if (!player.isCreativeLevelTwoOp() && !kingdom.canManage(player.getUuid())) {
			return OperationResult.fail("只有本王国管理成员可以训练单位。");
		}
		if (!canAfford(kingdom, plan)) {
			return OperationResult.fail("王国资源不足，无法训练" + plan.name() + "。需要：" + plan.describeCost());
		}
		int queueLimit = trainingQueueLimit(city);
		if (city.trainingQueue.size() >= queueLimit) {
			return OperationResult.fail("兵营训练队列已满：" + city.trainingQueue.size() + "/" + queueLimit + "。");
		}

		pay(kingdom, plan);
		int specializationDiscount = CitySpecialization.from(city.specialization) == CitySpecialization.MILITARY ? 120 : 0;
		int trainingTicks = Math.max(200, plan.baseTicks() - (city.barracksLevel - 1) * 120 - specializationDiscount);
		city.trainingQueue.add(new TrainingQueueEntry(plan.name(), trainingTicks));
		KindomStore.get().save();
		return OperationResult.success(sourceName + "已加入训练队列：" + plan.name() + "，队列 " + city.trainingQueue.size() + "/" + queueLimit + "。");
	}

	public static int buildingLevel(CityData city, CityBuilding building) {
		return switch (building) {
			case WALL -> city.wallLevel;
			case WAREHOUSE -> city.warehouseLevel;
			case BARRACKS -> city.barracksLevel;
			case FARM -> city.farmLevel;
			case ARROW_TOWER -> city.arrowTowerLevel;
		};
	}

	public static void setBuildingLevel(CityData city, KingdomData kingdom, CityBuilding building, int level) {
		switch (building) {
			case WALL -> {
				city.wallLevel = level;
				city.level = Math.max(city.level, level);
				city.coreHealth = city.maxHealth();
			}
			case WAREHOUSE -> city.warehouseLevel = level;
			case BARRACKS -> city.barracksLevel = level;
			case FARM -> city.farmLevel = level;
			case ARROW_TOWER -> city.arrowTowerLevel = level;
		}
	}

	public static int trainingQueueLimit(CityData city) {
		int bonus = CitySpecialization.from(city.specialization) == CitySpecialization.MILITARY ? 2 : 0;
		return 2 + city.barracksLevel * 2 + bonus;
	}

	public static int idlePopulation(CityData city) {
		return Math.max(0, city.population - city.farmers - city.engineers);
	}

	public static int workerEfficiency(CityData city) {
		int efficiency = 100
				+ city.farmers * 4
				+ city.engineers * 3
				+ Math.max(0, city.farmLevel - 1) * 10
				+ Math.max(0, city.warehouseLevel - 1) * 5;
		CityTaskPolicy policy = CityTaskPolicy.from(city.taskPolicy);
		if (policy == CityTaskPolicy.PRODUCTION) {
			efficiency += 15;
		} else if (policy == CityTaskPolicy.REPAIR) {
			efficiency -= 5;
		}
		return Math.max(60, Math.min(200, efficiency));
	}

	public static int maintenanceEfficiency(CityData city) {
		int efficiency = 100 + city.engineers * 8 + Math.max(0, city.level - 1) * 5;
		if (CityTaskPolicy.from(city.taskPolicy) == CityTaskPolicy.REPAIR) {
			efficiency += 25;
		}
		return Math.max(80, Math.min(220, efficiency));
	}

	public static String prerequisiteError(CityData city, CityBuilding building, int nextLevel) {
		if (building == CityBuilding.WALL) {
			if (nextLevel == 3 && !atLeast(city, 2, CityBuilding.WAREHOUSE, CityBuilding.BARRACKS, CityBuilding.FARM, CityBuilding.ARROW_TOWER)) {
				return "升级城墙到 3 级前，需要仓库、兵营、农庄、箭塔都达到 2 级。";
			}
			if (nextLevel == 4 && !atLeast(city, 3, CityBuilding.WAREHOUSE, CityBuilding.BARRACKS, CityBuilding.FARM, CityBuilding.ARROW_TOWER)) {
				return "升级城墙到 4 级前，需要仓库、兵营、农庄、箭塔都达到 3 级。";
			}
		}
		if (building == CityBuilding.WAREHOUSE && nextLevel == 3 && city.wallLevel < 2) {
			return "升级仓库到 3 级前，需要城墙达到 2 级。";
		}
		if (building == CityBuilding.BARRACKS && nextLevel == 3 && (city.wallLevel < 2 || city.warehouseLevel < 2)) {
			return "升级兵营到 3 级前，需要城墙和仓库都达到 2 级。";
		}
		if (building == CityBuilding.FARM && nextLevel == 3 && city.warehouseLevel < 2) {
			return "升级农庄到 3 级前，需要仓库达到 2 级。";
		}
		if (building == CityBuilding.ARROW_TOWER && nextLevel == 3 && (city.wallLevel < 2 || city.barracksLevel < 2)) {
			return "升级箭塔到 3 级前，需要城墙和兵营都达到 2 级。";
		}
		return null;
	}

	private static boolean atLeast(CityData city, int level, CityBuilding... buildings) {
		for (CityBuilding building : buildings) {
			if (buildingLevel(city, building) < level) {
				return false;
			}
		}
		return true;
	}

	public static Text cityReport(CityData city, KingdomData kingdom) {
		return Text.literal("城池：" + city.name
				+ "\n所属王国：" + kingdom.name
				+ "\n等级：" + city.level + "，范围：" + city.radius() + "，核心生命：" + city.coreHealth + "/" + city.maxHealth()
				+ "\n人口：" + city.population + "，空闲人口：" + idlePopulation(city) + "，建筑：" + city.buildingCount + "，农民：" + city.farmers + "，工兵：" + city.engineers
				+ "\n工作效率：" + workerEfficiency(city) + "%，维护效率：" + maintenanceEfficiency(city) + "%"
				+ "\n当前策略：" + CityTaskPolicy.from(city.taskPolicy).displayName()
				+ "\n建筑等级：城墙 " + city.wallLevel + "，仓库 " + city.warehouseLevel + "，兵营 " + city.barracksLevel + "，农庄 " + city.farmLevel + "，箭塔 " + city.arrowTowerLevel
				+ "\n训练队列：" + city.trainingQueue.size() + "/" + trainingQueueLimit(city)
				+ "\n资源上限：" + kingdom.resourceCap()
				+ "\n木材 " + kingdom.get(KingdomResource.WOOD) + " / 石料 " + kingdom.get(KingdomResource.STONE)
				+ " / 铁 " + kingdom.get(KingdomResource.IRON) + " / 粮食 " + kingdom.get(KingdomResource.FOOD)
				+ " / 金币 " + kingdom.get(KingdomResource.COIN) + " / 魔晶 " + kingdom.get(KingdomResource.CRYSTAL));
	}

	private static boolean canAfford(KingdomData kingdom, TrainingPlan plan) {
		return kingdom.get(KingdomResource.WOOD) >= plan.wood()
				&& kingdom.get(KingdomResource.IRON) >= plan.iron()
				&& kingdom.get(KingdomResource.FOOD) >= plan.food();
	}

	private static boolean canPay(KingdomData kingdom, int wood, int stone, int iron, int food, int coin, int crystal) {
		return kingdom.get(KingdomResource.WOOD) >= wood
				&& kingdom.get(KingdomResource.STONE) >= stone
				&& kingdom.get(KingdomResource.IRON) >= iron
				&& kingdom.get(KingdomResource.FOOD) >= food
				&& kingdom.get(KingdomResource.COIN) >= coin
				&& kingdom.get(KingdomResource.CRYSTAL) >= crystal;
	}

	private static void pay(KingdomData kingdom, TrainingPlan plan) {
		kingdom.add(KingdomResource.WOOD, -plan.wood());
		kingdom.add(KingdomResource.IRON, -plan.iron());
		kingdom.add(KingdomResource.FOOD, -plan.food());
	}

	private static void pay(KingdomData kingdom, int wood, int stone, int iron, int food, int coin, int crystal) {
		kingdom.add(KingdomResource.WOOD, -wood);
		kingdom.add(KingdomResource.STONE, -stone);
		kingdom.add(KingdomResource.IRON, -iron);
		kingdom.add(KingdomResource.FOOD, -food);
		kingdom.add(KingdomResource.COIN, -coin);
		kingdom.add(KingdomResource.CRYSTAL, -crystal);
	}

	public record OperationResult(boolean success, String message) {
		public static OperationResult success(String message) {
			return new OperationResult(true, message);
		}

		public static OperationResult fail(String message) {
			return new OperationResult(false, message);
		}
	}

	public record TrainingPlan(String name, Item icon, int wood, int iron, int food, int baseTicks) {
		public static TrainingPlan from(Item item) {
			if (item == Items.WOODEN_HOE) {
				return farmer();
			}
			if (item == Items.WOODEN_PICKAXE) {
				return engineer();
			}
			if (item == Items.WOODEN_AXE) {
				return militia();
			}
			if (item == Items.WOODEN_SWORD) {
				return swordsman();
			}
			if (item == Items.BOW) {
				return archer();
			}
			return null;
		}

		public static TrainingPlan farmer() {
			return new TrainingPlan("农民", Items.WOODEN_HOE, 6, 0, 8, 500);
		}

		public static TrainingPlan engineer() {
			return new TrainingPlan("工兵", Items.WOODEN_PICKAXE, 10, 1, 6, 700);
		}

		public static TrainingPlan militia() {
			return new TrainingPlan("民兵", Items.WOODEN_AXE, 8, 0, 4, 600);
		}

		public static TrainingPlan swordsman() {
			return new TrainingPlan("剑士", Items.WOODEN_SWORD, 6, 2, 6, 900);
		}

		public static TrainingPlan archer() {
			return new TrainingPlan("弓兵", Items.BOW, 10, 0, 6, 1000);
		}

		public String describeCost() {
			return "木材 " + wood + "，铁 " + iron + "，粮食 " + food;
		}
	}
}
