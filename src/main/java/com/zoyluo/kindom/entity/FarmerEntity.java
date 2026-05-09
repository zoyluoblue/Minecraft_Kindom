package com.zoyluo.kindom.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.World;

public class FarmerEntity extends CitizenEntity {
	public FarmerEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
		equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_HOE));
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return CitizenEntity.createAttributes();
	}

	@Override
	public void tick() {
		super.tick();
		KingdomWorkerBehavior.tickFarmer(this);
	}
}
