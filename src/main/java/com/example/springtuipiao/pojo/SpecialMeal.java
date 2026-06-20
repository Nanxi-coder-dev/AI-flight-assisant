package com.example.springtuipiao.pojo;

public enum SpecialMeal {
    VEGETARIAN("Vegetarian", "素食"),
    VEGAN("Vegan", "纯素食"),
    GLUTEN_FREE("Gluten-free", "无麸质"),
    LOW_FAT("Low-fat", "低脂"),
    LOW_SODIUM("Low-sodium", "低钠"),
    MUSLIM("Muslim", "清真餐"),
    HINDU("Hindu", "印度教餐"),
    KOSHER("Kosher", "犹太餐"),
    DIABETIC("Diabetic", "糖尿病餐"),
    BLAND("Bland diet", "清淡餐"),
    CHILDREN("Children's meal", "儿童餐"),
    INFANT("Infant food", "婴儿食品");

    private final String englishName;
    private final String chineseName;

    SpecialMeal(String englishName, String chineseName) {
        this.englishName = englishName;
        this.chineseName = chineseName;
    }

    public String getEnglishName() {
        return englishName;
    }

    public String getChineseName() {
        return chineseName;
    }
}