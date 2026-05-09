package com.zoyluo.kindom;

import com.zoyluo.kindom.entity.client.KingdomSoldierRenderers;
import net.fabricmc.api.ClientModInitializer;

public class KindomClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KingdomSoldierRenderers.register();
	}
}
