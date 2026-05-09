package com.zoyluo.kindom.screen;

import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CitySpecialization;
import com.zoyluo.kindom.data.CityTaskPolicy;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.gameplay.CityOperations;
import com.zoyluo.kindom.gameplay.CityUpgradeCost;
import com.zoyluo.kindom.gameplay.KingdomTask;
import com.zoyluo.kindom.gameplay.WarOperations;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class CityCoreScreenHandler extends GenericContainerScreenHandler {
	private static final int SIZE = 54;
	private static final int OVERVIEW_SLOT = 45;
	private static final int BUILDING_SLOT = 46;
	private static final int TRAINING_SLOT = 47;
	private static final int EXPANSION_SLOT = 48;
	private static final int EXPLORE_SLOT = 49;
	private static final int WAR_SLOT = 50;
	private static final int MAINTENANCE_SLOT = 51;
	private static final int RESOURCE_SLOT = 52;
	private static final int REFRESH_SLOT = 53;
	private static final int REPORT_ACTION_SLOT = 16;
	private static final int FOUND_CITY_SLOT = 22;
	private static final int BALANCED_POLICY_SLOT = 28;
	private static final int PRODUCTION_POLICY_SLOT = 29;
	private static final int DEFENSE_POLICY_SLOT = 30;
	private static final int REPAIR_POLICY_SLOT = 31;
	private final UUID cityId;
	private final UUID viewerId;
	private final BlockPos corePos;
	private final SimpleInventory inventory;
	private Page page = Page.OVERVIEW;

	public CityCoreScreenHandler(int syncId, PlayerInventory playerInventory, ServerPlayerEntity player, CityData city, KingdomData kingdom, BlockPos corePos) {
		this(syncId, playerInventory, player.getUuid(), city.id, corePos, new SimpleInventory(SIZE));
		populate(city, kingdom);
	}

	private CityCoreScreenHandler(int syncId, PlayerInventory playerInventory, UUID viewerId, UUID cityId, BlockPos corePos, SimpleInventory inventory) {
		super(ScreenHandlerType.GENERIC_9X6, syncId, playerInventory, inventory, 6);
		this.viewerId = viewerId;
		this.cityId = cityId;
		this.corePos = corePos;
		this.inventory = inventory;
	}

	@Override
	public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity playerEntity) {
		if (slotIndex >= 0 && slotIndex < SIZE && playerEntity instanceof ServerPlayerEntity serverPlayer) {
			handlePanelClick(slotIndex, serverPlayer);
			return;
		}
		if (actionType == SlotActionType.QUICK_MOVE) {
			return;
		}
		super.onSlotClick(slotIndex, button, actionType, playerEntity);
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return player.squaredDistanceTo(corePos.getX() + 0.5D, corePos.getY() + 0.5D, corePos.getZ() + 0.5D) <= 64.0D;
	}

	private void handlePanelClick(int slot, ServerPlayerEntity serverPlayer) {
		Optional<CityContext> context = loadContext();
		if (context.isEmpty()) {
			serverPlayer.closeHandledScreen();
			serverPlayer.sendMessage(Text.literal("主城控制台数据已失效。"), false);
			return;
		}

		CityData city = context.get().city();
		KingdomData kingdom = context.get().kingdom();
		if (!kingdom.hasMember(serverPlayer.getUuid())) {
			serverPlayer.closeHandledScreen();
			serverPlayer.sendMessage(Text.literal("你已经不属于这座主城的王国，主城控制台已关闭。"), false);
			return;
		}

		Page targetPage = pageForSlot(slot);
		if (targetPage != null) {
			page = targetPage;
			refresh();
			return;
		}
		if (page == Page.OVERVIEW && slot == REPORT_ACTION_SLOT) {
			serverPlayer.sendMessage(CityOperations.cityReport(city, kingdom), false);
			return;
		}
		if (slot == REFRESH_SLOT) {
			serverPlayer.sendMessage(Text.literal("主城控制台已刷新。"), false);
			refresh();
			return;
		}

		if (page == Page.BUILDING) {
			CityBuilding building = buildingForSlot(slot);
			if (building != null) {
				CityOperations.OperationResult result = CityOperations.upgrade(serverPlayer, city, kingdom, building, true);
				serverPlayer.sendMessage(Text.literal(result.message()), false);
				refresh();
				return;
			}
		}

		if (page == Page.TRAINING) {
			CityOperations.TrainingPlan plan = trainingForSlot(slot);
			if (plan != null) {
				CityOperations.OperationResult result = CityOperations.queueTraining(serverPlayer, city, kingdom, plan, "主城控制台");
				serverPlayer.sendMessage(Text.literal(result.message()), false);
				refresh();
				return;
			}
		}

		if (page == Page.EXPANSION && slot == FOUND_CITY_SLOT) {
			CityOperations.OperationResult result = CityOperations.foundCityFromCore(serverPlayer, city, kingdom);
			serverPlayer.sendMessage(Text.literal(result.message()), false);
			refresh();
			return;
		}

		if (page == Page.EXPANSION) {
			CitySpecialization specialization = specializationForSlot(slot);
			if (specialization != null) {
				CityOperations.OperationResult result = CityOperations.chooseSpecialization(serverPlayer, city, kingdom, specialization);
				serverPlayer.sendMessage(Text.literal(result.message()), false);
				refresh();
				return;
			}
		}

		if (page == Page.MAINTENANCE) {
			CityOperations.OperationResult result = maintenanceForSlot(slot, serverPlayer, city, kingdom);
			if (result != null) {
				serverPlayer.sendMessage(Text.literal(result.message()), false);
				refresh();
				return;
			}
		}

		if (page == Page.WAR) {
			KingdomData target = warTargetForSlot(slot, kingdom);
			if (target != null) {
				CityOperations.OperationResult result = WarOperations.declareWar(serverPlayer, kingdom, target, false);
				serverPlayer.sendMessage(Text.literal(result.message()), false);
				refresh();
				return;
			}
		}

		if (page == Page.RESOURCE) {
			KingdomTask task = taskForSlot(slot);
			if (task != null) {
				if (!serverPlayer.isCreativeLevelTwoOp() && !kingdom.canManage(serverPlayer.getUuid())) {
					serverPlayer.sendMessage(Text.literal("只有本王国管理成员可以领取王国任务奖励。"), false);
					return;
				}
				serverPlayer.sendMessage(Text.literal(task.claim(kingdom)), false);
				refresh();
				return;
			}
		}

		if (page == Page.OVERVIEW) {
			CityTaskPolicy policy = policyForSlot(slot);
			if (policy != null) {
				if (!serverPlayer.isCreativeLevelTwoOp() && !kingdom.canManage(serverPlayer.getUuid())) {
					serverPlayer.sendMessage(Text.literal("只有本王国管理成员可以切换主城策略。"), false);
					return;
				}
				city.taskPolicy = policy.id();
				KindomStore.get().save();
				serverPlayer.sendMessage(Text.literal("主城策略已切换为：" + policy.displayName()), false);
				refresh();
			}
		}
	}

	private void refresh() {
		loadContext().ifPresent(context -> populate(context.city(), context.kingdom()));
		sendContentUpdates();
	}

	private Optional<CityContext> loadContext() {
		KindomStore store = KindomStore.get();
		Optional<CityData> city = store.cities.stream().filter(value -> value.id.equals(cityId)).findFirst();
		if (city.isEmpty()) {
			return Optional.empty();
		}
		Optional<KingdomData> kingdom = store.kingdomById(city.get().kingdomId);
		return kingdom.map(value -> new CityContext(city.get(), value));
	}

	private void populate(CityData city, KingdomData kingdom) {
		inventory.clear();
		fillFrame();
		addHeader(city, kingdom);
		switch (page) {
			case OVERVIEW -> populateOverview(city, kingdom);
			case BUILDING -> populateBuilding(city, kingdom);
			case TRAINING -> populateTraining(city, kingdom);
			case EXPANSION -> populateExpansion(city, kingdom);
			case EXPLORE -> populateExplore(city, kingdom);
			case WAR -> populateWar(city, kingdom);
			case MAINTENANCE -> populateMaintenance(city, kingdom);
			case RESOURCE -> populateResource(city, kingdom);
		}
		addNavigation();
	}

	private void fillFrame() {
		for (int slot = 0; slot < SIZE; slot++) {
			if (slot < 9 || slot >= 45 || slot % 9 == 0 || slot % 9 == 8) {
				inventory.setStack(slot, named(Items.GRAY_STAINED_GLASS_PANE, " "));
			}
		}
	}

	private void addHeader(CityData city, KingdomData kingdom) {
		inventory.setStack(1, named(Kindom.CITY_CORE.asItem(), "主城控制台：" + page.displayName,
				"王国：" + kingdom.name,
				"城池：" + city.name,
				"权限：" + manageState(kingdom)));
		inventory.setStack(4, named(Items.BELL, "当前城池",
				"等级：" + city.level + "，范围：" + city.radius(),
				"核心生命：" + city.coreHealth + "/" + city.maxHealth(),
				"占领进度：" + city.captureProgress + "%"));
		inventory.setStack(7, named(Items.EMERALD, "资源速览",
				"木材：" + value(kingdom, KingdomResource.WOOD),
				"石料：" + value(kingdom, KingdomResource.STONE),
				"铁：" + value(kingdom, KingdomResource.IRON),
				"粮食：" + value(kingdom, KingdomResource.FOOD),
				"金币：" + value(kingdom, KingdomResource.COIN),
				"魔晶：" + value(kingdom, KingdomResource.CRYSTAL)));
	}

	private void populateOverview(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.WRITABLE_BOOK, "王国总览",
				"成员：" + kingdom.members.size(),
				"城池：" + kingdom.cities.size(),
				"资源上限：" + kingdom.resourceCap()));
		inventory.setStack(11, named(Items.OAK_DOOR, "建筑等级",
				"城墙：" + city.wallLevel + "/" + CityBuilding.WALL.maxLevel(),
				"仓库：" + city.warehouseLevel + "/" + CityBuilding.WAREHOUSE.maxLevel(),
				"兵营：" + city.barracksLevel + "/" + CityBuilding.BARRACKS.maxLevel(),
				"农庄：" + city.farmLevel + "/" + CityBuilding.FARM.maxLevel(),
				"箭塔：" + city.arrowTowerLevel + "/" + CityBuilding.ARROW_TOWER.maxLevel()));
		inventory.setStack(12, named(Items.PLAYER_HEAD, "人口与工种",
				"国民：" + city.population,
				"农民：" + city.farmers,
				"工兵：" + city.engineers,
				"空闲人口：" + CityOperations.idlePopulation(city),
				"工作效率：" + CityOperations.workerEfficiency(city) + "%",
				"维护效率：" + CityOperations.maintenanceEfficiency(city) + "%"));
		inventory.setStack(13, named(Items.CLOCK, "训练队列",
				"当前队列：" + city.trainingQueue.size() + "/" + CityOperations.trainingQueueLimit(city),
				trainingLine(city, 0),
				trainingLine(city, 1),
				trainingLine(city, 2),
				trainingLine(city, 3),
				trainingLine(city, 4)));
		inventory.setStack(14, named(Items.SHIELD, "防御状态",
				"箭塔等级：" + city.arrowTowerLevel,
				"战争期内核心生命降到 0 会被占领。",
				"夜晚人员会自动攻击城内敌对生物。"));
		inventory.setStack(REPORT_ACTION_SLOT, named(Items.BOOK, "输出详细报告",
				"点击后在聊天栏输出完整城池信息。",
				"适合截图、排查资源和等级。"));
		CityTaskPolicy activePolicy = CityTaskPolicy.from(city.taskPolicy);
		inventory.setStack(BALANCED_POLICY_SLOT, policyButton(activePolicy, CityTaskPolicy.BALANCED, Items.COMPASS,
				"均衡安排生产、巡逻和修复。"));
		inventory.setStack(PRODUCTION_POLICY_SLOT, policyButton(activePolicy, CityTaskPolicy.PRODUCTION, Items.WHEAT,
				"提高资源产出，夜间守城范围略小。"));
		inventory.setStack(DEFENSE_POLICY_SLOT, policyButton(activePolicy, CityTaskPolicy.DEFENSE, Items.SHIELD,
				"扩大夜间守城索敌范围。"));
		inventory.setStack(REPAIR_POLICY_SLOT, policyButton(activePolicy, CityTaskPolicy.REPAIR, Items.ANVIL,
				"优先修复主城核心，产出略低。"));
	}

	private void populateBuilding(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.STONE_BRICKS, "建筑管理",
				"升级会消耗王国资源。",
				"资源不足、前置不足或权限不足会显示原因。"));
		inventory.setStack(20, upgradeButton(city, kingdom, CityBuilding.WALL, Items.STONE_BRICKS));
		inventory.setStack(21, upgradeButton(city, kingdom, CityBuilding.WAREHOUSE, Items.CHEST));
		inventory.setStack(22, upgradeButton(city, kingdom, CityBuilding.BARRACKS, Items.SMITHING_TABLE));
		inventory.setStack(23, upgradeButton(city, kingdom, CityBuilding.FARM, Items.WHEAT));
		inventory.setStack(24, upgradeButton(city, kingdom, CityBuilding.ARROW_TOWER, Items.ARROW));
	}

	private void populateTraining(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.IRON_SWORD, "训练征兵",
				"兵营等级越高，队列容量越高，训练时间越短。",
				"训练完成后单位会在兵营自动生成。"));
		inventory.setStack(12, named(Items.CLOCK, "训练队列",
				"当前队列：" + city.trainingQueue.size() + "/" + CityOperations.trainingQueueLimit(city),
				trainingLine(city, 0),
				trainingLine(city, 1),
				trainingLine(city, 2),
				trainingLine(city, 3),
				trainingLine(city, 4)));
		inventory.setStack(29, trainingButton(city, kingdom, CityOperations.TrainingPlan.farmer()));
		inventory.setStack(30, trainingButton(city, kingdom, CityOperations.TrainingPlan.engineer()));
		inventory.setStack(31, trainingButton(city, kingdom, CityOperations.TrainingPlan.militia()));
		inventory.setStack(32, trainingButton(city, kingdom, CityOperations.TrainingPlan.swordsman()));
		inventory.setStack(33, trainingButton(city, kingdom, CityOperations.TrainingPlan.archer()));
	}

	private void populateExpansion(CityData city, KingdomData kingdom) {
		CitySpecialization specialization = CitySpecialization.from(city.specialization);
		inventory.setStack(10, named(Items.MAP, "分城扩张",
				"面对想扩张的方向点击建立分城。",
				"系统会在当前城池边界外寻找空地。",
				"分城会加入王国资源体系。"));
		inventory.setStack(12, named(Items.PAPER, "全部城池",
				"当前王国城池：" + kingdom.cities.size(),
				"当前城池：" + city.name,
				"当前专精：" + specialization.displayName()));
		inventory.setStack(FOUND_CITY_SLOT, foundCityButton(kingdom));
		inventory.setStack(29, specializationButton(city, kingdom, CitySpecialization.AGRICULTURE, Items.WHEAT));
		inventory.setStack(30, specializationButton(city, kingdom, CitySpecialization.MINING, Items.IRON_PICKAXE));
		inventory.setStack(31, specializationButton(city, kingdom, CitySpecialization.MILITARY, Items.IRON_SWORD));
		inventory.setStack(32, specializationButton(city, kingdom, CitySpecialization.TRADE, Items.GOLD_INGOT));
		inventory.setStack(33, specializationButton(city, kingdom, CitySpecialization.BORDER, Items.SHIELD));
	}

	private void populateExplore(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.SPYGLASS, "探索侦察",
				"自动侦察当前城池附近最近的 3 座城池。",
				"包含本国分城、其他王国城池和流亡王城。",
				"距离按当前城池核心水平距离计算。"));
		List<CityData> nearest = nearestCities(city);
		if (nearest.isEmpty()) {
			inventory.setStack(22, named(Items.MAP, "未发现城池",
					"当前世界没有其他已记录城池。",
					"建立分城或等待流亡王城出现后再查看。"));
			return;
		}
		int[] slots = {20, 22, 24};
		for (int index = 0; index < Math.min(3, nearest.size()); index++) {
			CityData target = nearest.get(index);
			inventory.setStack(slots[index], exploredCityStack(city, kingdom, target, index + 1));
		}
	}

	private void populateWar(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.IRON_SWORD, "外交战争",
				"点击王国按钮可以宣战。",
				"宣战消耗：" + WarOperations.declareCostDescription(),
				"宣战后 10 分钟准备期，战争期才能占领核心。"));
		inventory.setStack(12, named(Items.SHIELD, "本城战争状态",
				"所属王国：" + kingdom.name,
				"占领进度：" + city.captureProgress + "%",
				"防御策略：" + CityTaskPolicy.from(city.taskPolicy).displayName()));
		List<String> lines = WarOperations.warLines(KindomStore.get(), kingdom);
		inventory.setStack(14, named(Items.PAPER, "战争记录",
				listLine(lines, 0),
				listLine(lines, 1),
				listLine(lines, 2),
				listLine(lines, 3)));
		int slot = 20;
		for (KingdomData target : KindomStore.get().kingdoms) {
			if (target.id.equals(kingdom.id)) {
				continue;
			}
			inventory.setStack(slot, named(Items.RED_BANNER, "宣战：" + target.name,
					"城池：" + target.cities.size(),
					"消耗：" + WarOperations.declareCostDescription(),
					"权限：" + manageState(kingdom)));
			slot++;
			if (slot > 24) {
				break;
			}
		}
	}

	private void populateMaintenance(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.ANVIL, "城池维护",
				"维护会消耗资源。",
				"工兵越多，修复金币消耗越低。"));
		inventory.setStack(12, named(Items.IRON_INGOT, "维护状态",
				"核心生命：" + city.coreHealth + "/" + city.maxHealth(),
				"工兵：" + city.engineers,
				"维护效率：" + CityOperations.maintenanceEfficiency(city) + "%",
				"当前策略：" + CityTaskPolicy.from(city.taskPolicy).displayName()));
		inventory.setStack(20, named(Items.BEACON, "修复主城核心",
				"消耗：石料 120，铁 20，金币随工兵减少。",
				"点击后核心生命恢复到上限。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(21, named(Items.STONE_BRICKS, "修复城墙",
				"消耗：石料 180，铁 20，金币随工兵减少。",
				"按当前城墙等级补回主结构。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(22, named(Items.ARROW, "修复箭塔",
				"消耗：木材 80，石料 140，铁 15，金币随工兵减少。",
				"按当前箭塔等级补回主结构。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(23, named(Items.OAK_SIGN, "补放建筑告示牌",
				"消耗：木材 20。",
				"在城池主要建筑门口重新放置中文告示牌。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(24, named(Items.LAVA_BUCKET, "清理城内敌对生物",
				"消耗：金币 60，魔晶 1。",
				"只清理本城范围内的敌对生物。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(29, named(Items.POLISHED_ANDESITE, "修复主城地基",
				"消耗：木材 80，石料 220，金币随工兵减少。",
				"重建外缘护坡、支撑和平台边带。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(30, named(Items.STONE_BRICKS, "重铺城内道路",
				"消耗：石料 90，金币 25。",
				"恢复十字主路和中心广场。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(31, named(Items.SMOOTH_STONE, "重建城门引道",
				"消耗：木材 40，石料 120，金币 35。",
				"重建南门外石质引道并向下补基础。",
				"权限：" + manageState(kingdom)));
		inventory.setStack(32, named(Items.SPYGLASS, "检查城池结构",
				"不消耗资源。",
				"检查主城核心、城墙、道路和关键建筑是否缺失。",
				"权限：" + manageState(kingdom)));
	}

	private void populateResource(CityData city, KingdomData kingdom) {
		inventory.setStack(10, named(Items.CHEST, "资源管理",
				"资源上限：" + kingdom.resourceCap(),
				"城池数量：" + kingdom.cities.size(),
				"每 5 分钟自动结算一次。"));
		inventory.setStack(12, named(Items.EMERALD, "当前库存",
				"木材：" + value(kingdom, KingdomResource.WOOD),
				"石料：" + value(kingdom, KingdomResource.STONE),
				"铁：" + value(kingdom, KingdomResource.IRON),
				"粮食：" + value(kingdom, KingdomResource.FOOD),
				"金币：" + value(kingdom, KingdomResource.COIN),
				"魔晶：" + value(kingdom, KingdomResource.CRYSTAL)));
		inventory.setStack(14, named(Items.PAPER, "上一轮产出明细",
				reportLine(kingdom, 0),
				reportLine(kingdom, 1),
				reportLine(kingdom, 2),
				reportLine(kingdom, 3),
				reportLine(kingdom, 4),
				reportLine(kingdom, 5)));
		inventory.setStack(16, named(Items.WRITABLE_BOOK, "王国任务",
				"完成长期目标后点击任务领奖。",
				"任务奖励会直接进入王国资源。",
				"权限：" + manageState(kingdom)));
		int slot = 28;
		for (KingdomTask task : KingdomTask.values()) {
			inventory.setStack(slot, taskStack(task, kingdom));
			slot++;
		}
	}

	private void addNavigation() {
		inventory.setStack(OVERVIEW_SLOT, navButton(Page.OVERVIEW, Items.COMPASS));
		inventory.setStack(BUILDING_SLOT, navButton(Page.BUILDING, Items.STONE_BRICKS));
		inventory.setStack(TRAINING_SLOT, navButton(Page.TRAINING, Items.IRON_SWORD));
		inventory.setStack(EXPANSION_SLOT, navButton(Page.EXPANSION, Items.MAP));
		inventory.setStack(EXPLORE_SLOT, navButton(Page.EXPLORE, Items.SPYGLASS));
		inventory.setStack(WAR_SLOT, navButton(Page.WAR, Items.SHIELD));
		inventory.setStack(MAINTENANCE_SLOT, navButton(Page.MAINTENANCE, Items.ANVIL));
		inventory.setStack(RESOURCE_SLOT, navButton(Page.RESOURCE, Items.CHEST));
		inventory.setStack(REFRESH_SLOT, named(Items.CLOCK, "刷新控制台",
				"点击后重新读取王国和城池数据。"));
	}

	private ItemStack navButton(Page target, Item item) {
		String state = page == target ? "当前页面" : "点击切换";
		return named(item, target.displayName, state);
	}

	private ItemStack upgradeButton(CityData city, KingdomData kingdom, CityBuilding building, Item item) {
		int currentLevel = CityOperations.buildingLevel(city, building);
		if (currentLevel >= building.maxLevel()) {
			return named(item, building.displayName() + "已满级",
					"当前等级：" + currentLevel + "/" + building.maxLevel(),
					"这个建筑已经达到最高等级。");
		}
		int nextLevel = currentLevel + 1;
		CityUpgradeCost cost = CityUpgradeCost.of(building, nextLevel);
		String prerequisite = CityOperations.prerequisiteError(city, building, nextLevel);
		String state = prerequisite != null ? prerequisite : cost.canAfford(kingdom) ? "资源充足，点击升级。" : "资源不足，补齐后再升级。";
		return named(item, "升级" + building.displayName() + "到 " + nextLevel + " 级",
				"当前等级：" + currentLevel + "/" + building.maxLevel(),
				"消耗：" + cost.describe(),
				"权限：" + manageState(kingdom),
				state);
	}

	private ItemStack trainingButton(CityData city, KingdomData kingdom, CityOperations.TrainingPlan plan) {
		boolean enough = kingdom.get(KingdomResource.WOOD) >= plan.wood()
				&& kingdom.get(KingdomResource.IRON) >= plan.iron()
				&& kingdom.get(KingdomResource.FOOD) >= plan.food();
		String state = city.trainingQueue.size() >= CityOperations.trainingQueueLimit(city)
				? "队列已满。"
				: enough ? "资源充足，点击训练。" : "资源不足，补齐后再训练。";
		return named(plan.icon(), "训练" + plan.name(),
				"消耗：" + plan.describeCost(),
				"队列：" + city.trainingQueue.size() + "/" + CityOperations.trainingQueueLimit(city),
				"权限：" + manageState(kingdom),
				state);
	}

	private ItemStack foundCityButton(KingdomData kingdom) {
		String state = CityOperations.canAffordFoundCity(kingdom)
				? "资源充足，点击建立。"
				: "资源不足，补齐后再建立。";
		return named(Kindom.CITY_CORE.asItem(), "建立分城",
				"自动命名为王国分城编号。",
				"按你当前朝向，在城池边界外寻找空地。",
				"消耗：" + CityOperations.foundCityCostDescription(),
				"权限：" + manageState(kingdom),
				state);
	}

	private ItemStack specializationButton(CityData city, KingdomData kingdom, CitySpecialization specialization, Item item) {
		CitySpecialization current = CitySpecialization.from(city.specialization);
		String state;
		if (city.capital) {
			state = "主城暂时不能选择分城专精。";
		} else if (current == specialization) {
			state = "当前专精。";
		} else if (current != CitySpecialization.NONE) {
			state = "已有专精：" + current.displayName();
		} else {
			state = "点击选择，消耗木材 120，石料 120，粮食 80，金币 80。";
		}
		return named(item, specialization.displayName(),
				specialization.description(),
				"权限：" + manageState(kingdom),
				state);
	}

	private Page pageForSlot(int slot) {
		return switch (slot) {
			case OVERVIEW_SLOT -> Page.OVERVIEW;
			case BUILDING_SLOT -> Page.BUILDING;
			case TRAINING_SLOT -> Page.TRAINING;
			case EXPANSION_SLOT -> Page.EXPANSION;
			case EXPLORE_SLOT -> Page.EXPLORE;
			case WAR_SLOT -> Page.WAR;
			case MAINTENANCE_SLOT -> Page.MAINTENANCE;
			case RESOURCE_SLOT -> Page.RESOURCE;
			default -> null;
		};
	}

	private CityBuilding buildingForSlot(int slot) {
		return switch (slot) {
			case 20 -> CityBuilding.WALL;
			case 21 -> CityBuilding.WAREHOUSE;
			case 22 -> CityBuilding.BARRACKS;
			case 23 -> CityBuilding.FARM;
			case 24 -> CityBuilding.ARROW_TOWER;
			default -> null;
		};
	}

	private CityOperations.TrainingPlan trainingForSlot(int slot) {
		return switch (slot) {
			case 29 -> CityOperations.TrainingPlan.farmer();
			case 30 -> CityOperations.TrainingPlan.engineer();
			case 31 -> CityOperations.TrainingPlan.militia();
			case 32 -> CityOperations.TrainingPlan.swordsman();
			case 33 -> CityOperations.TrainingPlan.archer();
			default -> null;
		};
	}

	private CitySpecialization specializationForSlot(int slot) {
		return switch (slot) {
			case 29 -> CitySpecialization.AGRICULTURE;
			case 30 -> CitySpecialization.MINING;
			case 31 -> CitySpecialization.MILITARY;
			case 32 -> CitySpecialization.TRADE;
			case 33 -> CitySpecialization.BORDER;
			default -> null;
		};
	}

	private CityOperations.OperationResult maintenanceForSlot(int slot, ServerPlayerEntity player, CityData city, KingdomData kingdom) {
		return switch (slot) {
			case 20 -> CityOperations.repairCore(player, city, kingdom);
			case 21 -> CityOperations.repairWall(player, city, kingdom);
			case 22 -> CityOperations.repairArrowTowers(player, city, kingdom);
			case 23 -> CityOperations.replaceBuildingSigns(player, city, kingdom);
			case 24 -> CityOperations.clearHostiles(player, city, kingdom);
			case 29 -> CityOperations.repairFoundation(player, city, kingdom);
			case 30 -> CityOperations.repairRoads(player, city, kingdom);
			case 31 -> CityOperations.repairGateRamp(player, city, kingdom);
			case 32 -> CityOperations.auditCity(player, city, kingdom);
			default -> null;
		};
	}

	private KingdomTask taskForSlot(int slot) {
		int index = slot - 28;
		KingdomTask[] tasks = KingdomTask.values();
		if (index < 0 || index >= tasks.length) {
			return null;
		}
		return tasks[index];
	}

	private KingdomData warTargetForSlot(int slot, KingdomData ownKingdom) {
		if (slot < 20 || slot > 24) {
			return null;
		}
		int index = 20;
		for (KingdomData target : KindomStore.get().kingdoms) {
			if (target.id.equals(ownKingdom.id)) {
				continue;
			}
			if (index == slot) {
				return target;
			}
			index++;
			if (index > 24) {
				return null;
			}
		}
		return null;
	}

	private CityTaskPolicy policyForSlot(int slot) {
		return switch (slot) {
			case BALANCED_POLICY_SLOT -> CityTaskPolicy.BALANCED;
			case PRODUCTION_POLICY_SLOT -> CityTaskPolicy.PRODUCTION;
			case DEFENSE_POLICY_SLOT -> CityTaskPolicy.DEFENSE;
			case REPAIR_POLICY_SLOT -> CityTaskPolicy.REPAIR;
			default -> null;
		};
	}

	private ItemStack policyButton(CityTaskPolicy activePolicy, CityTaskPolicy policy, Item item, String description) {
		String state = activePolicy == policy ? "当前策略" : "点击切换";
		return named(item, policy.displayName(),
				description,
				"权限：" + (canManagePolicy() ? "你可以切换" : "权限不足"),
				state);
	}

	private boolean canManagePolicy() {
		Optional<CityContext> context = loadContext();
		return context.map(cityContext -> cityContext.kingdom().canManage(viewerId)).orElse(false);
	}

	private String manageState(KingdomData kingdom) {
		return kingdom.canManage(viewerId) ? "你可以操作" : "权限不足";
	}

	private String trainingLine(CityData city, int index) {
		if (city.trainingQueue.size() <= index) {
			return "队列 " + (index + 1) + "：空";
		}
		return "队列 " + (index + 1) + "：" + city.trainingQueue.get(index).soldierType + "，剩余 " + Math.max(1, city.trainingQueue.get(index).remainingTicks / 20) + " 秒";
	}

	private String value(KingdomData kingdom, KingdomResource resource) {
		return kingdom.get(resource) + "/" + kingdom.resourceCap();
	}

	private String reportLine(KingdomData kingdom, int index) {
		if (kingdom.lastEconomyReport == null || kingdom.lastEconomyReport.size() <= index) {
			return "明细 " + (index + 1) + "：暂无";
		}
		return kingdom.lastEconomyReport.get(index);
	}

	private List<CityData> nearestCities(CityData origin) {
		List<CityData> result = new ArrayList<>(KindomStore.get().cities.stream()
				.filter(city -> !city.id.equals(origin.id))
				.filter(city -> city.worldKey.equals(origin.worldKey))
				.sorted(Comparator.comparingLong(city -> distanceSquared(origin, city)))
				.limit(3)
				.toList());
		return result;
	}

	private ItemStack exploredCityStack(CityData origin, KingdomData ownKingdom, CityData target, int rank) {
		KindomStore store = KindomStore.get();
		KingdomData owner = store.kingdomById(target.kingdomId).orElse(null);
		String ownerName = owner == null ? "未知王国" : owner.name;
		String relation = relationName(store, ownKingdom, target);
		int distance = (int) Math.round(Math.sqrt(distanceSquared(origin, target)));
		CitySpecialization specialization = CitySpecialization.from(target.specialization);
		String threat = owner != null && owner.npc ? "流亡势力" : "常规城池";
		return named(relation.equals("敌对") ? Items.RED_BANNER : Items.FILLED_MAP, "探索结果 " + rank + "：" + target.name,
				"所属王国：" + ownerName + "（" + relation + "）",
				"距离：" + distance + " 格",
				"等级：" + target.level + "，范围：" + target.radius(),
				"核心生命：" + target.coreHealth + "/" + target.maxHealth(),
				"专精：" + specialization.displayName(),
				"威胁：" + threat + "，预估兵力 " + estimatedSoldiers(target),
				"坐标：" + target.x + " " + target.y + " " + target.z);
	}

	private String relationName(KindomStore store, KingdomData ownKingdom, CityData target) {
		if (ownKingdom.id.equals(target.kingdomId)) {
			return "本国";
		}
		if (store.areEnemies(ownKingdom.id, target.kingdomId)) {
			return "敌对";
		}
		return "中立";
	}

	private long distanceSquared(CityData first, CityData second) {
		long dx = first.x - second.x;
		long dz = first.z - second.z;
		return dx * dx + dz * dz;
	}

	private int estimatedSoldiers(CityData city) {
		return Math.max(2, city.level + city.barracksLevel * 3 + city.arrowTowerLevel * 2);
	}

	private String listLine(List<String> lines, int index) {
		if (lines.size() <= index) {
			return "记录 " + (index + 1) + "：空";
		}
		return lines.get(index);
	}

	private ItemStack taskStack(KingdomTask task, KingdomData kingdom) {
		String state;
		Item item;
		if (task.completed(kingdom)) {
			state = "已领取";
			item = Items.LIME_DYE;
		} else if (task.canClaim(kingdom)) {
			state = "已完成，点击领取";
			item = Items.GOLD_INGOT;
		} else {
			state = "进行中";
			item = Items.PAPER;
		}
		return named(item, task.title(),
				task.description(),
				"进度：" + task.progressText(kingdom),
				"奖励：" + task.rewardText(),
				state);
	}

	private ItemStack named(Item item, String name, String... lore) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
		stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(lore).stream().<Text>map(Text::literal).toList()));
		return stack;
	}

	private enum Page {
		OVERVIEW("王国总览"),
		BUILDING("建筑管理"),
		TRAINING("训练征兵"),
		EXPANSION("分城扩张"),
		EXPLORE("探索侦察"),
		WAR("外交战争"),
		MAINTENANCE("城池维护"),
		RESOURCE("资源管理");

		private final String displayName;

		Page(String displayName) {
			this.displayName = displayName;
		}
	}

	private record CityContext(CityData city, KingdomData kingdom) {
	}
}
