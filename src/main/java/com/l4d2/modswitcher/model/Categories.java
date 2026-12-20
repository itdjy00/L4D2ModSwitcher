package com.l4d2.modswitcher.model;

import java.util.List;

/**
 * 默认模块目录（相对池根目录的路径，"/" 分隔）。顺序即 GUI 树中的显示顺序。
 * 既用于启动时建目录，也用于扫描时对子文件夹排序（在此列表中的排前面，其余按字母序排后）。
 */
public final class Categories {

    public static final List<String> DEFAULT_FOLDERS = List.of(
            "Survivors",
            "Survivors/Bill", "Survivors/Coach", "Survivors/Ellis", "Survivors/Francis",
            "Survivors/Louis", "Survivors/Nick", "Survivors/Rochelle", "Survivors/Zoey",
            "Weapons", "Melee", "Meds", "Throwables", "Props",
            "SpecialInfected",
            "SpecialInfected/Boomer", "SpecialInfected/Hunter", "SpecialInfected/Smoker",
            "SpecialInfected/Charger", "SpecialInfected/Spitter", "SpecialInfected/Jockey",
            "SpecialInfected/Tank", "SpecialInfected/Witch"
    );

    private Categories() {
    }
}
