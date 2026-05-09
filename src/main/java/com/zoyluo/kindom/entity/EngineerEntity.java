package com.zoyluo.kindom.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.World;

public class EngineerEntity extends CitizenEntity {
	public EngineerEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
		equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_PICKAXE));
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return CitizenEntity.createAttributes();
	}

	@Override
	public void tick() {
		super.tick();
		KingdomWorkerBehavior.tickEngineer(this);
	}
}
