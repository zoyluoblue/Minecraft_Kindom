const fs = require("fs");
const path = require("path");

const root = path.resolve(__dirname, "..");

function read(relativePath) {
  return fs.readFileSync(path.join(root, relativePath), "utf8");
}

function requireText(file, needle, label) {
  if (!read(file).includes(needle)) {
    throw new Error(`${label}: missing "${needle}" in ${file}`);
  }
}

function rejectText(file, needle, label) {
  if (read(file).includes(needle)) {
    throw new Error(`${label}: unexpected "${needle}" in ${file}`);
  }
}

function rejectFile(relativePath, label) {
  if (fs.existsSync(path.join(root, relativePath))) {
    throw new Error(`${label}: unexpected file ${relativePath}`);
  }
}

function requireFootprint(file, name, expected, label) {
  const text = read(file);
  const pattern = new RegExp(`new Footprint\\("${name}",\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\)`);
  const match = text.match(pattern);
  if (!match) {
    throw new Error(`${label}: missing footprint for ${name}`);
  }
  const actual = match.slice(1).map(Number);
  if (actual.join(",") !== expected.join(",")) {
    throw new Error(`${label}: ${name} footprint is ${actual.join(",")}, expected ${expected.join(",")}`);
  }
}

function validateCapitalFootprints(file) {
  const text = read(file);
  const pattern = /new Footprint\("([^"]+)",\s*(-?\d+),\s*(-?\d+),\s*(-?\d+),\s*(-?\d+)\)/g;
  const footprints = [];
  let match;
  while ((match = pattern.exec(text)) !== null) {
    footprints.push({
      name: match[1],
      minX: Number(match[2]),
      maxX: Number(match[3]),
      minZ: Number(match[4]),
      maxZ: Number(match[5])
    });
  }
  const issues = [];
  for (let i = 0; i < footprints.length; i++) {
    const current = footprints[i];
    const maxAbs = Math.max(Math.abs(current.minX), Math.abs(current.maxX), Math.abs(current.minZ), Math.abs(current.maxZ));
    if (maxAbs >= 49) {
      issues.push(`${current.name} is too close to the initial wall`);
    }
    const crossesNorthSouthRoad = current.minX <= 2 && current.maxX >= -2;
    const crossesEastWestRoad = current.minZ <= 2 && current.maxZ >= -2;
    if (current.name !== "主城议政厅" && (crossesNorthSouthRoad || crossesEastWestRoad)) {
      issues.push(`${current.name} overlaps the center road`);
    }
    for (let j = i + 1; j < footprints.length; j++) {
      const other = footprints[j];
      const overlaps = Math.max(current.minX, other.minX) <= Math.min(current.maxX, other.maxX)
        && Math.max(current.minZ, other.minZ) <= Math.min(current.maxZ, other.maxZ);
      if (overlaps) {
        issues.push(`${current.name} overlaps ${other.name}`);
      }
    }
  }
  if (issues.length > 0) {
    throw new Error(`capital footprint validation failed:\n${issues.join("\n")}`);
  }
}

const checks = [
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildCorePavilion", "core pavilion generator"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildCoreHallFoundation", "core hall foundation"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildCoreHallExteriorDetails", "core hall exterior details"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildCoreHallCornerTower", "enterable corner towers"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildCoreHallDoorSigns", "four door signs"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildCoreHallInterior", "core hall interior"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "主入口", "main entrance label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "军事议事门", "military door label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "后勤议事门", "logistics door label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "内政议事门", "civic door label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "王座区", "core hall throne label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "战争沙盘", "core hall war table label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "王国地图", "core hall map label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "资源议事", "core hall resource label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "军事命令", "core hall military command label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "分城档案", "core hall subcity archive label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "王国宝库", "core hall treasury label"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "BLUE_CARPET", "war table river does not use flowing water"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildWatchtowerCivicEnhancements", "watchtower functional floors and bridge details"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "coreState", "core block preservation"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildBarracksGrandRoof", "barracks grand roof"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildBarracksMezzanine", "barracks mezzanine"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "buildLogisticsMezzanine", "logistics mezzanine"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "MilitaryStructureKit.buildCorePavilion", "initial core pavilion"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildOtherCityBeautyLayer", "other city beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildFarmBeautyLayer", "farm beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildResidentialBeautyLayer", "residential beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildRoadAndPlazaBeautyLayer", "road and plaza beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildSouthGateExteriorBeautyLayer", "south gate exterior beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildPublicFacilityBeautyLayer", "public facility beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildAnimalPen", "animal pens"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildResidentialHouse", "residential houses"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildMedicalTent", "medical tent"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/KindomCityGenerator.java", "buildHighLampTower", "high lamp tower"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "MilitaryStructureKit.buildCorePavilion", "upgraded core pavilion"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "buildGateTower", "double tower gatehouse"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "buildWallBeautyLayer", "wall beauty layer"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "buildOuterMoatAndPalisade", "wall moat and palisade"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "buildWarehouseCivicEnhancements", "warehouse multi-floor logistics details"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "buildBarracksCivicEnhancements", "barracks office and armory details"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "buildSparringRing", "barracks sparring ring"),
  () => requireText("src/main/java/com/zoyluo/kindom/generation/CityUpgradeBuilder.java", "LadderBlock.FACING", "gatehouse ladder"),
  () => requireText("src/main/java/com/zoyluo/kindom/data/CityLayout.java", "allowsCenterRoadOverlap", "pavilion layout rule"),
  () => requireFootprint("src/main/java/com/zoyluo/kindom/data/CityLayout.java", "主城议政厅", [-16, 16, -16, 18], "core hall footprint"),
  () => requireFootprint("src/main/java/com/zoyluo/kindom/data/CityLayout.java", "兵营训练场", [20, 40, -15, -7], "barracks training court stays clear of core hall"),
  () => requireFootprint("src/main/java/com/zoyluo/kindom/data/CityLayout.java", "果园", [-13, -3, 24, 32], "orchard moved away from core hall"),
  () => requireFootprint("src/main/java/com/zoyluo/kindom/data/CityLayout.java", "农庄岗亭", [17, 21, 6, 10], "farm checkpoint moved away from core hall"),
  () => requireFootprint("src/main/java/com/zoyluo/kindom/data/CityLayout.java", "指挥帐篷", [-18, -12, 34, 40], "command tent moved away from core hall"),
  () => validateCapitalFootprints("src/main/java/com/zoyluo/kindom/data/CityLayout.java"),
  () => requireText("readme.md", "原创程序化生成规则", "README schematic note"),
  () => requireText("readme.md", "中心大殿", "README core hall note"),
  () => requireText("readme.md", "王国宝库", "README treasury note"),
  () => requireText("readme.md", "双塔门楼", "README gatehouse note"),
  () => requireText("readme.md", "CITY_OTHER_BEAUTY_CHECKLIST.md", "README other beauty checklist"),
  () => requireText("readme.md", "公共市场", "README public market note"),
  () => requireText("readme.md", "医疗帐篷", "README medical tent note"),
  () => requireText("CITY_BEAUTY_CHECKLIST.md", "- [x] 议政厅 1", "city beauty checklist"),
  () => requireText("CITY_BEAUTY_CHECKLIST.md", "无法完成项", "city beauty unresolved list"),
  () => requireText("CITY_OTHER_BEAUTY_CHECKLIST.md", "- [x] 农庄 1", "other beauty farm checklist"),
  () => requireText("CITY_OTHER_BEAUTY_CHECKLIST.md", "- [x] 民居区 1", "other beauty residential checklist"),
  () => requireText("CITY_OTHER_BEAUTY_CHECKLIST.md", "- [x] 中心广场与道路 1", "other beauty plaza checklist"),
  () => requireText("CITY_OTHER_BEAUTY_CHECKLIST.md", "- [x] 南门检查站与军事外景 1", "other beauty south gate checklist"),
  () => requireText("CITY_OTHER_BEAUTY_CHECKLIST.md", "- [x] 城市公共景观与功能设施 1", "other beauty public facility checklist"),
  () => requireText("CITY_OTHER_BEAUTY_CHECKLIST.md", "无法完成项", "other beauty unresolved list"),
  () => requireText("readme.md", "## 创造模式测试流程", "README merged creative flow"),
  () => requireText("readme.md", "## 城池维护和资源明细", "README merged maintenance details"),
  () => requireText("readme.md", "## 探索侦察", "README merged exploration details"),
  () => requireText("readme.md", "## 士兵系统", "README merged soldier details"),
  () => requireText("readme.md", "## 领地保护", "README merged territory protection"),
  () => rejectText("src/main/java/com/zoyluo/kindom/generation/MilitaryStructureKit.java", "Blocks.WHITE_BED", "no barracks bed clutter"),
  () => rejectText("CITY_OTHER_BEAUTY_CHECKLIST.md", "- [ ]", "other beauty checklist has no unchecked items"),
  () => rejectText("readme.md", "更多床", "README stale bed wording"),
  () => rejectFile("GAMEPLAY_GUIDE.md", "GAMEPLAY_GUIDE content merged into README")
];

for (const check of checks) {
  check();
}

console.log("city beauty validation passed");
