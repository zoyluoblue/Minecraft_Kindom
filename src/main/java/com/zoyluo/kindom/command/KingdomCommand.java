package com.zoyluo.kindom.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CityLayout;
import com.zoyluo.kindom.data.CitySpecialization;
import com.zoyluo.kindom.data.CityTaskPolicy;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.data.WarData;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import com.zoyluo.kindom.entity.CitizenEntity;
import com.zoyluo.kindom.entity.KingdomEntityEquipment;
import com.zoyluo.kindom.gameplay.CityOperations;
import com.zoyluo.kindom.gameplay.WarOperations;
import com.zoyluo.kindom.generation.CityUpgradeBuilder;
import com.zoyluo.kindom.generation.KindomCityGenerator;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class KingdomCommand {
	private KingdomCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(literal("kingdom")
				.then(literal("create").then(argument("name", StringArgumentType.greedyString()).executes(context -> createKingdom(context.getSource(), StringArgumentType.getString(context, "name")))))
				.then(literal("leave").executes(context -> leaveKingdom(context.getSource())))
				.then(literal("disband")
						.executes(context -> disbandOwnKingdom(context.getSource()))
						.then(argument("name", StringArgumentType.greedyString())
								.requires(source -> source.hasPermissionLevel(2))
								.executes(context -> disbandNamedKingdom(context.getSource(), StringArgumentType.getString(context, "name")))))
				.then(literal("info").executes(context -> info(context.getSource())))
				.then(literal("city")
						.then(literal("info").executes(context -> cityInfo(context.getSource())))
						.then(literal("layout").executes(context -> cityLayout(context.getSource())))
						.then(literal("found").then(argument("name", StringArgumentType.greedyString()).executes(context -> foundCity(context.getSource(), StringArgumentType.getString(context, "name")))))
						.then(literal("explore").executes(context -> exploreCities(context.getSource())))
						.then(literal("signs").executes(context -> placeCitySigns(context.getSource())))
						.then(literal("upgrade_all").requires(source -> source.hasPermissionLevel(2)).executes(context -> upgradeAllCityBuildings(context.getSource())))
						.then(literal("upgrade")
								.then(literal("城墙").executes(context -> upgradeCity(context.getSource(), "城墙")))
								.then(literal("仓库").executes(context -> upgradeCity(context.getSource(), "仓库")))
								.then(literal("兵营").executes(context -> upgradeCity(context.getSource(), "兵营")))
								.then(literal("农庄").executes(context -> upgradeCity(context.getSource(), "农庄")))
								.then(literal("箭塔").executes(context -> upgradeCity(context.getSource(), "箭塔")))
								.then(argument("building", StringArgumentType.greedyString())
										.executes(context -> upgradeCity(context.getSource(), StringArgumentType.getString(context, "building"))))))
				.then(literal("resource")
						.then(literal("fill").requires(source -> source.hasPermissionLevel(2)).executes(context -> fillResources(context.getSource())))
						.then(literal("add").requires(source -> source.hasPermissionLevel(2))
								.then(argument("resource", StringArgumentType.word())
										.then(argument("amount", IntegerArgumentType.integer(1))
												.executes(context -> addResource(context.getSource(), StringArgumentType.getString(context, "resource"), IntegerArgumentType.getInteger(context, "amount")))))))
				.then(literal("soldier")
						.then(literal("spawn").requires(source -> source.hasPermissionLevel(2))
								.then(argument("type", StringArgumentType.word())
										.then(argument("amount", IntegerArgumentType.integer(1, 64))
												.executes(context -> spawnSoldiers(context.getSource(), StringArgumentType.getString(context, "type"), IntegerArgumentType.getInteger(context, "amount")))))))
				.then(literal("war")
						.then(literal("declare").then(argument("target", StringArgumentType.greedyString()).executes(context -> declareWar(context.getSource(), StringArgumentType.getString(context, "target")))))
						.then(literal("status").executes(context -> warStatus(context.getSource()))))));
	}

	private static int createKingdom(ServerCommandSource source, String name) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		if (store.kingdomOfPlayer(player.getUuid()).isPresent()) {
			source.sendError(Text.literal("你已经属于一个王国。"));
			return 0;
		}
		if (store.kingdomByName(name).isPresent()) {
			source.sendError(Text.literal("王国名称已存在。"));
			return 0;
		}
		KingdomData kingdom = new KingdomData(name, player.getUuid());
		store.kingdoms.add(kingdom);
		Optional<CityData> city = KindomCityGenerator.generateCapital((ServerWorld) player.getWorld(), player, kingdom);
		if (city.isEmpty()) {
			store.kingdoms.remove(kingdom);
			store.save();
			source.sendError(Text.literal("王国创建失败：主城未生成。"));
			return 0;
		}
		store.cities.add(city.get());
		kingdom.cities.add(city.get().id);
		kingdom.capitalCityId = city.get().id;
		store.save();
		source.sendFeedback(() -> Text.literal("已创建王国：" + name + "，主城：" + city.get().name + "，坐标：" + city.get().x + " " + city.get().y + " " + city.get().z), false);
		return 1;
	}

	private static int leaveKingdom(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<KingdomData> kingdom = store.kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		KingdomData data = kingdom.get();
		if (data.king.equals(player.getUuid())) {
			source.sendError(Text.literal("国王不能直接退出王国。请使用 /kingdom disband 解散王国。"));
			return 0;
		}
		data.members.remove(player.getUuid());
		store.save();
		source.sendFeedback(() -> Text.literal("你已退出王国：" + data.name), false);
		return 1;
	}

	private static int disbandOwnKingdom(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<KingdomData> kingdom = store.kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		KingdomData data = kingdom.get();
		if (!data.king.equals(player.getUuid()) && !source.hasPermissionLevel(2)) {
			source.sendError(Text.literal("只有国王可以解散自己的王国。"));
			return 0;
		}
		return disband(source, store, data);
	}

	private static int disbandNamedKingdom(ServerCommandSource source, String name) {
		KindomStore store = KindomStore.get();
		Optional<KingdomData> kingdom = store.kingdomByName(name);
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("找不到王国：" + name));
			return 0;
		}
		return disband(source, store, kingdom.get());
	}

	private static int disband(ServerCommandSource source, KindomStore store, KingdomData kingdom) {
		String name = kingdom.name;
		int cityCount = kingdom.cities.size();
		store.disbandKingdom(kingdom);
		store.save();
		source.sendFeedback(() -> Text.literal("已解散王国：" + name + "，清理城池数据 " + cityCount + " 个，相关战争记录已移除。"), false);
		return 1;
	}

	private static int info(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		KingdomData data = kingdom.get();
		source.sendFeedback(() -> Text.literal("王国：" + data.name + "，成员：" + data.members.size() + "，城池：" + data.cities.size()), false);
		source.sendFeedback(() -> Text.literal("资源 木材:" + data.get(KingdomResource.WOOD)
				+ " 石料:" + data.get(KingdomResource.STONE)
				+ " 铁:" + data.get(KingdomResource.IRON)
				+ " 粮食:" + data.get(KingdomResource.FOOD)
				+ " 金币:" + data.get(KingdomResource.COIN)
				+ " 魔晶:" + data.get(KingdomResource.CRYSTAL)
				+ " 上限:" + data.resourceCap()), false);
		return 1;
	}

	private static int cityInfo(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		Optional<CityData> city = KindomStore.get().cityAt(player.getWorld(), player.getBlockPos());
		if (city.isEmpty()) {
			source.sendError(Text.literal("你当前不在城池范围内。"));
			return 0;
		}
		CityData data = city.get();
		source.sendFeedback(() -> Text.literal("城池：" + data.name + " 等级:" + data.level + " 半径:" + data.radius() + " 核心生命:" + data.coreHealth + "/" + data.maxHealth() + " 占领进度:" + data.captureProgress + "%"), false);
		source.sendFeedback(() -> Text.literal("建筑等级 城墙:" + data.wallLevel + " 仓库:" + data.warehouseLevel + " 兵营:" + data.barracksLevel + " 农庄:" + data.farmLevel + " 箭塔:" + data.arrowTowerLevel + " 训练队列:" + data.trainingQueue.size() + " 策略:" + CityTaskPolicy.from(data.taskPolicy).displayName()), false);
		return 1;
	}

	private static int cityLayout(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		Optional<CityData> city = KindomStore.get().cityAt(player.getWorld(), player.getBlockPos());
		if (city.isEmpty()) {
			source.sendError(Text.literal("你当前不在城池范围内。"));
			return 0;
		}
		CityData data = city.get();
		source.sendFeedback(() -> Text.literal(data.name + " 最高级建筑占地报告：中心 " + data.x + " " + data.y + " " + data.z), false);
		for (CityLayout.Footprint footprint : CityLayout.maxLevelFootprints()) {
			source.sendFeedback(() -> Text.literal(footprint.name()
					+ " X:" + (data.x + footprint.minX()) + ".." + (data.x + footprint.maxX())
					+ " Z:" + (data.z + footprint.minZ()) + ".." + (data.z + footprint.maxZ())), false);
		}
		List<String> issues = CityLayout.validateCapitalFootprints();
		if (issues.isEmpty()) {
			source.sendFeedback(() -> Text.literal("布局验证通过：最高级建筑不会压中心道路、互相嵌套或贴近初始城墙。"), false);
			return 1;
		}
		for (String issue : issues) {
			source.sendError(Text.literal("布局警告：" + issue));
		}
		return 0;
	}

	private static int foundCity(ServerCommandSource source, String name) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<KingdomData> kingdom = store.kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		CityOperations.OperationResult result = CityOperations.foundCityAtPlayerFacing(player, kingdom.get(), name, source.hasPermissionLevel(2));
		if (!result.success()) {
			source.sendError(Text.literal(result.message()));
			return 0;
		}
		source.sendFeedback(() -> Text.literal(result.message()), false);
		return 1;
	}

	private static int exploreCities(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<CityData> origin = store.cityAt(player.getWorld(), player.getBlockPos());
		if (origin.isEmpty()) {
			source.sendError(Text.literal("你当前不在城池范围内。"));
			return 0;
		}
		Optional<KingdomData> ownKingdom = store.kingdomById(origin.get().kingdomId);
		List<CityData> nearest = store.cities.stream()
				.filter(city -> !city.id.equals(origin.get().id))
				.filter(city -> city.worldKey.equals(origin.get().worldKey))
				.sorted(Comparator.comparingLong(city -> distanceSquared(origin.get(), city)))
				.limit(3)
				.toList();
		if (nearest.isEmpty()) {
			source.sendFeedback(() -> Text.literal("探索结果：附近没有其他已记录城池。"), false);
			return 1;
		}
		source.sendFeedback(() -> Text.literal("探索结果：距离 " + origin.get().name + " 最近的 " + nearest.size() + " 座城池"), false);
		for (int i = 0; i < nearest.size(); i++) {
			CityData target = nearest.get(i);
			KingdomData owner = store.kingdomById(target.kingdomId).orElse(null);
			String ownerName = owner == null ? "未知王国" : owner.name;
			String relation = ownKingdom.map(kingdom -> relationName(store, kingdom, target)).orElse("未知");
			int distance = (int) Math.round(Math.sqrt(distanceSquared(origin.get(), target)));
			String threat = owner != null && owner.npc ? "流亡势力，预估兵力 " + estimatedSoldiers(target) : "常规城池，预估兵力 " + estimatedSoldiers(target);
			int rank = i + 1;
			source.sendFeedback(() -> Text.literal(rank + ". " + target.name
					+ " | 王国：" + ownerName + "（" + relation + "）"
					+ " | 距离：" + distance
					+ " | 等级：" + target.level
					+ " | 专精：" + CitySpecialization.from(target.specialization).displayName()
					+ " | " + threat
					+ " | 坐标：" + target.x + " " + target.y + " " + target.z), false);
		}
		return nearest.size();
	}

	private static int upgradeCity(ServerCommandSource source, String buildingName) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<CityData> city = store.cityAt(player.getWorld(), player.getBlockPos());
		if (city.isEmpty()) {
			source.sendError(Text.literal("你当前不在城池范围内。"));
			return 0;
		}
		Optional<KingdomData> kingdom = store.kingdomById(city.get().kingdomId);
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("这座城池没有有效的所属王国。"));
			return 0;
		}
		if (!source.hasPermissionLevel(2) && !kingdom.get().canManage(player.getUuid())) {
			source.sendError(Text.literal("只有本王国管理成员可以升级城池建筑。"));
			return 0;
		}
		CityBuilding building = CityBuilding.parse(buildingName);
		if (building == null) {
			source.sendError(Text.literal("未知建筑。可用：城墙、仓库、兵营、农庄、箭塔"));
			return 0;
		}
		CityOperations.OperationResult result = CityOperations.upgrade(player, city.get(), kingdom.get(), building, false);
		if (!result.success()) {
			source.sendError(Text.literal(result.message()));
			return 0;
		}
		source.sendFeedback(() -> Text.literal(result.message()), false);
		return 1;
	}

	private static int placeCitySigns(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<CityData> city = store.cityAt(player.getWorld(), player.getBlockPos());
		if (city.isEmpty()) {
			source.sendError(Text.literal("你当前不在城池范围内。"));
			return 0;
		}
		Optional<KingdomData> kingdom = store.kingdomById(city.get().kingdomId);
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("这座城池没有有效的所属王国。"));
			return 0;
		}
		if (!source.hasPermissionLevel(2) && !kingdom.get().canManage(player.getUuid())) {
			source.sendError(Text.literal("只有本王国管理成员可以补放城池告示牌。"));
			return 0;
		}
		if (player.getWorld() instanceof ServerWorld serverWorld) {
			KindomCityGenerator.placeBuildingSigns(serverWorld, city.get());
		}
		source.sendFeedback(() -> Text.literal("已补放 " + city.get().name + " 的建筑告示牌。"), false);
		return 1;
	}

	private static int upgradeAllCityBuildings(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<CityData> city = store.cityAt(player.getWorld(), player.getBlockPos());
		if (city.isEmpty()) {
			source.sendError(Text.literal("你当前不在城池范围内。"));
			return 0;
		}
		Optional<KingdomData> kingdom = store.kingdomById(city.get().kingdomId);
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("这座城池没有有效的所属王国。"));
			return 0;
		}
		for (CityBuilding building : CityBuilding.values()) {
			int currentLevel = CityOperations.buildingLevel(city.get(), building);
			if (currentLevel < building.maxLevel()) {
				CityOperations.setBuildingLevel(city.get(), kingdom.get(), building, building.maxLevel());
				if (player.getWorld() instanceof ServerWorld serverWorld) {
					CityUpgradeBuilder.apply(serverWorld, city.get(), building, building.maxLevel());
					KingdomEntityEquipment.refreshCityEntities(serverWorld, city.get().id);
				}
			}
		}
		if (player.getWorld() instanceof ServerWorld serverWorld) {
			KindomCityGenerator.placeBuildingSigns(serverWorld, city.get());
		}
		store.save();
		source.sendFeedback(() -> Text.literal("已将 " + city.get().name + " 的所有主城建筑升级到最高等级。"), false);
		return 1;
	}

	private static int fillResources(ServerCommandSource source) {
		ServerPlayerEntity player = requirePlayer(source);
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		int cap = kingdom.get().resourceCap();
		for (KingdomResource resource : KingdomResource.values()) {
			kingdom.get().resources.put(resource, cap);
		}
		KindomStore.get().save();
		source.sendFeedback(() -> Text.literal("已补满当前王国所有资源到上限：" + cap), false);
		return 1;
	}

	private static int addResource(ServerCommandSource source, String resourceName, int amount) {
		ServerPlayerEntity player = requirePlayer(source);
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		KingdomResource resource = parseResource(resourceName);
		if (resource == null) {
			source.sendError(Text.literal("未知资源。可用：木材、石料、铁、粮食、金币、魔晶"));
			return 0;
		}
		int accepted = kingdom.get().add(resource, amount);
		KindomStore.get().save();
		source.sendFeedback(() -> Text.literal("已给王国增加 " + resource.displayName() + " x" + accepted
				+ "，当前 " + kingdom.get().get(resource) + "/" + kingdom.get().resourceCap()), false);
		return 1;
	}

	private static int spawnSoldiers(ServerCommandSource source, String type, int amount) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<KingdomData> kingdom = store.kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		Optional<CityData> city = store.cityAt(player.getWorld(), player.getBlockPos());
		EntityType<? extends PathAwareEntity> entityType = switch (type.toLowerCase(Locale.ROOT)) {
			case "民兵" -> Kindom.MILITIA;
			case "剑士" -> Kindom.SWORDSMAN;
			case "弓兵" -> Kindom.ARCHER;
			case "农民" -> Kindom.FARMER;
			case "工兵" -> Kindom.ENGINEER;
			case "militia" -> Kindom.MILITIA;
			case "swordsman" -> Kindom.SWORDSMAN;
			case "archer" -> Kindom.ARCHER;
			case "farmer" -> Kindom.FARMER;
			case "engineer" -> Kindom.ENGINEER;
			default -> null;
		};
		if (entityType == null) {
			source.sendError(Text.literal("未知单位类型。可用：farmer、engineer、militia、swordsman、archer"));
			return 0;
		}
		BlockPos pos = player.getBlockPos();
		for (int i = 0; i < amount; i++) {
			PathAwareEntity unit = entityType.create(player.getWorld(), SpawnReason.COMMAND);
			if (unit != null) {
				var cityId = city.map(value -> value.id).orElse(null);
				if (unit instanceof AbstractKingdomSoldierEntity soldier) {
					soldier.setOwnership(kingdom.get().id, cityId);
				} else if (unit instanceof CitizenEntity citizen) {
					citizen.setOwnership(kingdom.get().id, cityId);
					if (city.isPresent() && unit.getType().equals(Kindom.FARMER)) {
						city.get().farmers++;
					} else if (city.isPresent() && unit.getType().equals(Kindom.ENGINEER)) {
						city.get().engineers++;
					}
				}
				unit.refreshPositionAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, player.getYaw(), 0.0F);
				player.getWorld().spawnEntity(unit);
			}
		}
		store.save();
		source.sendFeedback(() -> Text.literal("已生成单位 " + type + " x" + amount), false);
		return amount;
	}

	private static int declareWar(ServerCommandSource source, String targetName) {
		ServerPlayerEntity player = requirePlayer(source);
		KindomStore store = KindomStore.get();
		Optional<KingdomData> attacker = store.kingdomOfPlayer(player.getUuid());
		Optional<KingdomData> defender = store.kingdomByName(targetName);
		if (attacker.isEmpty()) {
			source.sendError(Text.literal("你还没有加入王国。"));
			return 0;
		}
		if (defender.isEmpty()) {
			source.sendError(Text.literal("找不到目标王国。"));
			return 0;
		}
		if (attacker.get().id.equals(defender.get().id)) {
			source.sendError(Text.literal("不能向自己的王国宣战。"));
			return 0;
		}
		CityOperations.OperationResult result = WarOperations.declareWar(player, attacker.get(), defender.get(), source.hasPermissionLevel(2));
		if (!result.success()) {
			source.sendError(Text.literal(result.message()));
			return 0;
		}
		source.sendFeedback(() -> Text.literal(result.message()), false);
		return 1;
	}

	private static int warStatus(ServerCommandSource source) {
		long now = System.currentTimeMillis();
		KindomStore store = KindomStore.get();
		if (store.wars.isEmpty()) {
			source.sendFeedback(() -> Text.literal("当前没有战争记录。"), false);
			return 1;
		}
		for (WarData war : store.wars) {
			String attacker = store.kingdomById(war.attacker).map(kingdom -> kingdom.name).orElse("未知王国");
			String defender = store.kingdomById(war.defender).map(kingdom -> kingdom.name).orElse("未知王国");
			String state = war.isActive(now) ? "战争期" : now < war.startsAtMillis ? "准备期" : "已结束";
			long remainingSeconds = Math.max(0L, (war.endsAtMillis - now) / 1000L);
			source.sendFeedback(() -> Text.literal(attacker + " vs " + defender + "：" + state
					+ "，占领 " + war.attackerCaptures + ":" + war.defenderCaptures
					+ "，剩余 " + remainingSeconds / 60L + " 分钟"), false);
		}
		return 1;
	}

	private static long distanceSquared(CityData first, CityData second) {
		long dx = first.x - second.x;
		long dz = first.z - second.z;
		return dx * dx + dz * dz;
	}

	private static String relationName(KindomStore store, KingdomData ownKingdom, CityData target) {
		if (ownKingdom.id.equals(target.kingdomId)) {
			return "本国";
		}
		if (store.areEnemies(ownKingdom.id, target.kingdomId)) {
			return "敌对";
		}
		return "中立";
	}

	private static int estimatedSoldiers(CityData city) {
		return Math.max(2, city.level + city.barracksLevel * 3 + city.arrowTowerLevel * 2);
	}

	private static KingdomResource parseResource(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "木材" -> KingdomResource.WOOD;
			case "石料" -> KingdomResource.STONE;
			case "铁" -> KingdomResource.IRON;
			case "粮食" -> KingdomResource.FOOD;
			case "金币" -> KingdomResource.COIN;
			case "魔晶" -> KingdomResource.CRYSTAL;
			case "wood" -> KingdomResource.WOOD;
			case "stone" -> KingdomResource.STONE;
			case "iron" -> KingdomResource.IRON;
			case "food" -> KingdomResource.FOOD;
			case "coin" -> KingdomResource.COIN;
			case "crystal" -> KingdomResource.CRYSTAL;
			default -> null;
		};
	}

	private static ServerPlayerEntity requirePlayer(ServerCommandSource source) {
		try {
			return source.getPlayerOrThrow();
		} catch (Exception exception) {
			throw new IllegalStateException("This command requires a player", exception);
		}
	}
}
