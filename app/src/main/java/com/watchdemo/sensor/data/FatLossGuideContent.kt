package com.watchdemo.sensor.data

object FatLossGuideContent {
    val chapters: List<GuideChapter> = listOf(
        GuideChapter(
            id = 1,
            title = "1. 自适应代谢与周预算",
            subtitle = "为什么不需要死磕某一天热量",
            bullets = listOf(
                "本表采用开源 Adaptive TDEE 算法：初期按「静息基础+实测步数+运动」防重复计算；记录满 5~10 天后结合真实体重趋势自动校准你的真实代谢。",
                "采用 7 天滚动周预算：食堂偶尔吃了一顿油大盖饭不会前功尽弃，系统会自动把缺口平摊到后几天。",
                "周末称重也没关系：Gap-Aware EWMA 算法会自动按间隔天数平滑掉饮水/盐分波动。",
            ),
        ),
        GuideChapter(
            id = 2,
            title = "2. 校园食堂打菜避坑",
            subtitle = "不节食也能在食堂稳稳瘦",
            bullets = listOf(
                "打菜顺序：先夹 1 份绿叶菜 → 1 份去皮肉/蛋/豆腐 → 最后只要半碗~二两米饭。",
                "最大热量陷阱是炒菜底油和浓汁：用一碗清汤或白开水涮一下菜，每顿能凭空少吃 150~250 kcal。",
                "鸡腿去皮、不喝麻辣烫/面条底汤，同时省下热量和 800mg+ 钠。",
            ),
        ),
        GuideChapter(
            id = 3,
            title = "3. 控钠与防假性涨重",
            subtitle = "吃太咸次日涨 1~2 斤都是水",
            bullets = listOf(
                "国标 GB 28050：低钠 ≤120mg/100g；本表默认 ≥600mg 亮红灯。每日总钠建议 < 2000mg。",
                "蒸土豆/红薯/玉米是减脂神器（土豆每百克仅 81 卡、钠 5.9mg、高钾排钠），薯片辣条才是高油高钠刺客。",
                "吃咸了别焦虑：多喝 500ml 水，1~2 天水分排出体重就会掉回真实趋势线。",
            ),
        ),
        GuideChapter(
            id = 4,
            title = "4. 小卖部 69 码速查",
            subtitle = "3 秒识破千焦(kJ)陷阱",
            bullets = listOf(
                "国内零食表标「千焦 kJ」，除以 4.184 才是大卡 kcal（如 2100 kJ ≈ 502 kcal，堪比两碗米饭）。",
                "在本表「69码」页输后 4~6 位即可离线查询 2,086 款零食；没收录的可输 kJ 自动换算并永久保存。",
            ),
        ),
        GuideChapter(
            id = 5,
            title = "5. 手表零耗电使用技巧",
            subtitle = "完全不需要本软件常驻后台",
            bullets = listOf(
                "步数复用手表硬件 MCU 计步器：退掉本软件也照常计步，打开看一眼就自动同步，几乎零耗电。",
                "体育课/操场跑建议优先用「零耗电补录」（或用手表自带双芯运动跑完后点一下补录），无需长时间开本软件心率耗电。",
            ),
        ),
    )
}
