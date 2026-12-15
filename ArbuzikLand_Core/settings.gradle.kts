rootProject.name = "ArbuzikLand_Core"

// API — отдельный модуль: остальные плагины компилируются только против него
// (includeBuild("../ArbuzikLand_Core") + compileOnly("fun.arbuzikland:arbuzikland-api")).
include("arbuzikland-api")
project(":arbuzikland-api").projectDir = file("api")
