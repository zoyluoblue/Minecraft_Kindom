package com.zoyluo.kindom.item;

import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import com.zoyluo.kindom.gameplay.ArmyGroupService;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

import java.util.List;
import java.util.Optional;

public class CommandStaffItem extends Item {
	public CommandStaffItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (user.getWorld().isClient || !(user instanceof ServerPlayerEntity player)) {
			return ActionResult.SUCCESS;
		}
		if (entity instanceof AbstractKingdomSoldierEntity soldier) {
			Text message = user.isSneaking()
					? ArmyGroupService.removeUnit(player, soldier)
					: ArmyGroupService.addUnit(player, soldier);
			player.sendMessage(message, false);
			return ActionResult.SUCCESS;
		}
		player.sendMessage(Text.literal("指挥棒只能编组本国士兵。"), false);
		return ActionResult.FAIL;
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		if (context.getWorld().isClient || !(context.getPlayer() instanceof ServerPlayerEntity player)) {
			return ActionResult.SUCCESS;
		}
		Optional<CityData> city = KindomStore.get().coreAt(context.getWorld(), context.getBlockPos());
		if (city.isPresent()) {
			player.sendMessage(ArmyGroupService.setCityTarget(player, context.getWorld(), city.get()), false);
			return ActionResult.SUCCESS;
		}
		if (player.isSneaking()) {
			player.sendMessage(ArmyGroupService.setGatherPoint(player, context.getWorld(), context.getBlockPos().up()), false);
			return ActionResult.SUCCESS;
		}
		player.sendMessage(Text.literal("潜行右键地面设置集结点，右键城池核心设置进攻或回防目标。"), false);
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.kindom.command_staff"));
	}
}
