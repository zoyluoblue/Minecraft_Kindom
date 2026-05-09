package com.zoyluo.kindom.generation;

public record CityGenerationConfig(
		int wallRadius,
		int wallHeight,
		int clearHeight,
		int citizens,
		int militia,
		int swordsmen
) {
	public static final CityGenerationConfig VILLAGE = new CityGenerationConfig(50, 5, 18, 6, 2, 1);
}
