package com.watchdemo.sensor.data

/**
 * Comprehensive 84-item Chinese Home Breakfast & School Canteen Calorie Catalog:
 * Covers both home breakfasts (居家早饭) and school canteen windows (食堂早饭/主食/素菜/荤菜/盖饭面/饮品零食)
 * so both day students and boarding/general open-source users can log in 1 tap.
 */
object CanteenCatalog {

    val categories = listOf("全部", "居家早饭", "食堂早饭", "主食", "素菜", "荤菜", "盖饭面", "饮品零食")

    val items: List<QuickMealPreset> = listOf(
        // === 居家早饭 (14) ===
        QuickMealPreset("牛奶煮燕麦 (1碗)", "居家早饭", 300, 245, 11.0f, 4.5f, 38.0f, 95, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("无糖酸奶 + 水果", "居家早饭", 250, 185, 7.2f, 4.0f, 30.0f, 65, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("全麦三明治 (蛋+菜)", "居家早饭", 150, 275, 14.0f, 9.0f, 34.0f, 340, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("居家蒸红薯 / 蒸山药", "居家早饭", 190, 150, 2.5f, 0.3f, 34.0f, 28, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("家常番茄鸡蛋面(1碗)", "居家早饭", 380, 340, 14.0f, 8.0f, 52.0f, 680, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("白粥+煮蛋+少许咸菜", "居家早饭", 360, 195, 9.0f, 5.2f, 28.0f, 520, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("黑咖啡 / 无糖美式", "居家早饭", 300, 10, 0.3f, 0f, 1.5f, 5, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("自制无糖拿铁 (1杯)", "居家早饭", 280, 135, 7.5f, 7.0f, 10.0f, 105, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("居家蛋白奶昔 (1杯)", "居家早饭", 300, 140, 24.0f, 2.0f, 6.0f, 120, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("家常少油鸡蛋饼(1张)", "居家早饭", 130, 265, 11.0f, 11.0f, 30.0f, 390, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("自煮水饺/小馄饨(碗)", "居家早饭", 280, 320, 13.0f, 10.0f, 44.0f, 650, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("吐司抹花生酱 (2片)", "居家早饭", 100, 325, 10.0f, 14.0f, 39.0f, 310, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("家常鸡蛋灌饼 (1个)", "居家早饭", 150, 355, 12.0f, 16.0f, 40.0f, 580, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("家常葱油拌面 (1碗)", "居家早饭", 260, 410, 10.0f, 15.0f, 58.0f, 790, TrafficLight.RED, canRinseOil = false),

        // === 食堂早饭 (12) ===
        QuickMealPreset("水煮蛋 (1个)", "食堂早饭", 55, 72, 6.3f, 4.8f, 0.6f, 65, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("茶叶蛋 (1个)", "食堂早饭", 55, 78, 6.5f, 4.9f, 1.0f, 260, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("煎荷包蛋 (1个)", "食堂早饭", 65, 125, 6.4f, 10.5f, 0.8f, 140, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("纯牛奶 (1盒250ml)", "食堂早饭", 250, 155, 8.0f, 8.5f, 12.0f, 120, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("原味豆浆 (1杯)", "食堂早饭", 300, 75, 5.5f, 2.0f, 8.5f, 20, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("白米粥 / 小米粥", "食堂早饭", 300, 115, 2.5f, 0.4f, 25.0f, 10, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("鲜肉大包 (1个)", "食堂早饭", 100, 230, 8.5f, 8.0f, 31.0f, 380, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("素菜包 / 豆沙包", "食堂早饭", 95, 195, 5.5f, 4.5f, 33.0f, 290, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("全麦吐司 (2片)", "食堂早饭", 80, 190, 7.5f, 2.5f, 34.0f, 260, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("烧麦 / 煎饺 (4个)", "食堂早饭", 120, 285, 8.0f, 12.0f, 36.0f, 460, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("油条 (1根)", "食堂早饭", 70, 270, 4.8f, 15.0f, 29.0f, 410, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("手抓饼 (加蛋不加肠)", "食堂早饭", 160, 395, 11.0f, 20.0f, 42.0f, 680, TrafficLight.RED, canRinseOil = false),

        // === 主食 (10) ===
        QuickMealPreset("白米饭 (半碗/一两)", "主食", 100, 116, 2.6f, 0.3f, 25.6f, 4, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("白米饭 (标准一碗)", "主食", 200, 232, 5.2f, 0.6f, 51.2f, 8, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("白米饭 (大碗三两)", "主食", 300, 348, 7.8f, 0.9f, 76.8f, 12, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("蒸玉米 (1根)", "主食", 200, 165, 4.5f, 1.8f, 34.0f, 12, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("蒸红薯 (1个中等)", "主食", 200, 160, 2.4f, 0.4f, 37.0f, 35, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("蒸土豆 (200g)", "主食", 200, 145, 4.0f, 0.4f, 32.0f, 10, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("白馒头 (1个)", "主食", 100, 223, 7.0f, 1.1f, 47.0f, 165, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("花卷 (1个)", "主食", 105, 240, 6.8f, 3.2f, 46.0f, 260, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("食堂炒面 / 炒河粉", "主食", 350, 620, 15.0f, 25.0f, 82.0f, 1380, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("鸡蛋炒饭 (1份)", "主食", 380, 680, 16.0f, 26.0f, 94.0f, 1250, TrafficLight.RED, canRinseOil = true),

        // === 素菜 (12) ===
        QuickMealPreset("清炒油麦菜/生菜", "素菜", 180, 105, 2.8f, 6.5f, 7.5f, 390, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("蒜蓉西兰花 (1份)", "素菜", 180, 120, 5.5f, 6.0f, 10.0f, 410, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("凉拌黄瓜/海带丝", "素菜", 160, 80, 2.0f, 3.5f, 9.0f, 480, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("清炒豆芽 / 冬瓜", "素菜", 180, 95, 3.0f, 5.5f, 8.0f, 380, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("醋溜白菜 (1份)", "素菜", 180, 115, 2.5f, 6.5f, 10.5f, 460, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("蒸鸡蛋羹 (1碗)", "素菜", 180, 130, 10.5f, 7.5f, 4.0f, 420, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("紫菜蛋花汤 (1碗)", "素菜", 250, 48, 3.5f, 2.0f, 4.0f, 560, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("食堂番茄炒蛋", "素菜", 200, 235, 11.5f, 16.0f, 11.0f, 680, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("酸辣/青椒土豆丝", "素菜", 200, 245, 4.0f, 13.0f, 28.0f, 640, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("麻婆豆腐 (1份)", "素菜", 200, 260, 14.0f, 18.0f, 10.0f, 980, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("干煸四季豆 (吸油)", "素菜", 180, 320, 5.0f, 24.0f, 21.0f, 820, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("地三鲜 / 烧茄子", "素菜", 200, 385, 4.0f, 29.0f, 26.0f, 890, TrafficLight.RED, canRinseOil = true),

        // === 荤菜 (14) ===
        QuickMealPreset("卤鸡腿 (去皮1个)", "荤菜", 120, 185, 26.0f, 8.0f, 2.0f, 540, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("卤鸡腿 (带皮1个)", "荤菜", 150, 270, 27.0f, 16.0f, 3.0f, 690, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("清蒸/红烧鱼块", "荤菜", 160, 215, 26.0f, 10.0f, 5.0f, 580, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("番茄炖牛腩 (1份)", "荤菜", 200, 265, 22.0f, 14.0f, 12.0f, 690, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("土豆炖牛肉 (1份)", "荤菜", 200, 290, 21.0f, 13.0f, 22.0f, 720, TrafficLight.GREEN, canRinseOil = true),
        QuickMealPreset("香干炒肉丝 (1份)", "荤菜", 180, 265, 19.0f, 17.0f, 9.0f, 780, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("青椒炒肉丝 (1份)", "荤菜", 180, 275, 18.0f, 18.5f, 9.0f, 790, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("木须肉 (1份)", "荤菜", 180, 285, 16.0f, 20.0f, 10.0f, 760, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("宫保鸡丁 (1份)", "荤菜", 180, 315, 21.0f, 19.0f, 15.0f, 890, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("狮子头 / 肉丸(2个)", "荤菜", 160, 345, 17.0f, 24.0f, 15.0f, 880, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("炸鸡腿 / 脆皮鸡排", "荤菜", 160, 430, 24.0f, 28.0f, 20.0f, 920, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("回锅肉 (1份)", "荤菜", 170, 445, 15.0f, 38.0f, 9.0f, 960, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("红烧肉 (5块)", "荤菜", 160, 460, 16.0f, 39.0f, 11.0f, 840, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("糖醋里脊 / 锅包肉", "荤菜", 180, 485, 18.0f, 27.0f, 42.0f, 860, TrafficLight.RED, canRinseOil = false),

        // === 盖饭面 (10) ===
        QuickMealPreset("杂粮煎饼 (少酱不加脆)", "盖饭面", 200, 355, 13.0f, 10.0f, 52.0f, 620, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("清汤馄饨 (1碗)", "盖饭面", 360, 380, 15.0f, 12.0f, 52.0f, 1120, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("水饺 (10个)", "盖饭面", 220, 410, 16.0f, 15.0f, 52.0f, 780, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("牛肉拉面 (不喝汤)", "盖饭面", 420, 460, 18.0f, 11.0f, 72.0f, 1180, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("麻辣烫 (多菜不喝汤)", "盖饭面", 450, 480, 24.0f, 20.0f, 50.0f, 1450, TrafficLight.YELLOW, canRinseOil = true),
        QuickMealPreset("黄焖鸡米饭 (含饭)", "盖饭面", 500, 680, 32.0f, 24.0f, 82.0f, 1580, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("鸡公煲配米饭", "盖饭面", 500, 690, 31.0f, 25.0f, 84.0f, 1650, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("食堂盖浇饭 (1份)", "盖饭面", 480, 710, 20.0f, 28.0f, 94.0f, 1480, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("麻辣香锅 (配饭)", "盖饭面", 500, 740, 26.0f, 36.0f, 76.0f, 1980, TrafficLight.RED, canRinseOil = true),
        QuickMealPreset("隆江猪脚饭 (1份)", "盖饭面", 500, 780, 28.0f, 38.0f, 82.0f, 1620, TrafficLight.RED, canRinseOil = true),

        // === 饮品零食 (12) ===
        QuickMealPreset("白开水 / 矿泉水", "饮品零食", 500, 0, 0f, 0f, 0f, 0, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("东方树叶 / 无糖茶", "饮品零食", 500, 0, 0f, 0f, 0f, 15, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("无糖气泡水 (1瓶)", "饮品零食", 480, 0, 0f, 0f, 0f, 35, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("苹果 / 梨 / 橘子", "饮品零食", 170, 90, 0.7f, 0.3f, 22.0f, 3, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("香蕉 (1根中等)", "饮品零食", 120, 105, 1.3f, 0.3f, 26.0f, 2, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("即食鸡胸肉 (1袋)", "饮品零食", 100, 135, 26.0f, 2.2f, 2.5f, 450, TrafficLight.GREEN, canRinseOil = false),
        QuickMealPreset("三分糖果茶 (中杯)", "饮品零食", 500, 210, 0.5f, 0f, 52.0f, 35, TrafficLight.YELLOW, canRinseOil = false),
        QuickMealPreset("可乐 / 雪碧 (500ml)", "饮品零食", 500, 215, 0f, 0f, 53.0f, 55, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("小卖部烤肠 (1根)", "饮品零食", 80, 240, 9.0f, 18.0f, 10.0f, 680, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("全糖奶茶 (中杯)", "饮品零食", 500, 420, 4.0f, 14.0f, 68.0f, 95, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("辣条 (一大包)", "饮品零食", 100, 435, 8.0f, 22.0f, 51.0f, 1850, TrafficLight.RED, canRinseOil = false),
        QuickMealPreset("大包薯片 / 桶装泡面", "饮品零食", 100, 500, 7.5f, 26.0f, 58.0f, 1450, TrafficLight.RED, canRinseOil = false),
    )
}
