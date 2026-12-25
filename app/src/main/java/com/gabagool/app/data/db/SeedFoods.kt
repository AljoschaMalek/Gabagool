package com.gabagool.app.data.db

/**
 * Curated starter pack of clean German & international whole-food staples.
 * Values are standard per-100g references with German names and shorthand aliases ready from day 1.
 */
object SeedFoods {

    fun initialFoods(): List<FoodItemEntity> = listOf(
        FoodItemEntity(
            nameEn = "Low-Fat Quark (Magerquark)",
            nameDe = "Speisequark Magerstufe (Magerquark)",
            aliasesCsv = "mq,quark,magerquark",
            kcalPer100g = 67.0, proteinPer100g = 12.0, carbsPer100g = 4.0, fatPer100g = 0.2, fiberPer100g = 0.0,
            defaultPortionLabel = "tub (250g)", defaultPortionGrams = 250.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Skyr (Plain)",
            nameDe = "Skyr Natur",
            aliasesCsv = "skyr",
            kcalPer100g = 63.0, proteinPer100g = 11.0, carbsPer100g = 4.0, fatPer100g = 0.2, fiberPer100g = 0.0,
            defaultPortionLabel = "cup (200g)", defaultPortionGrams = 200.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Psyllium Husk",
            nameDe = "Flohsamenschalen",
            aliasesCsv = "fs,psyllium,husk,flohsamen,floor",
            kcalPer100g = 190.0, proteinPer100g = 2.0, carbsPer100g = 2.0, fatPer100g = 0.5, fiberPer100g = 85.0,
            defaultPortionLabel = "tsp (5g)", defaultPortionGrams = 5.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Rolled Oats",
            nameDe = "Haferflocken",
            aliasesCsv = "hf,oats,hafer,haferflocken",
            kcalPer100g = 372.0, proteinPer100g = 13.5, carbsPer100g = 58.7, fatPer100g = 7.0, fiberPer100g = 10.0,
            defaultPortionLabel = "bowl (60g)", defaultPortionGrams = 60.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Whey Protein Powder",
            nameDe = "Whey Protein Pulver",
            aliasesCsv = "whey,protein,shake",
            kcalPer100g = 385.0, proteinPer100g = 78.0, carbsPer100g = 6.0, fatPer100g = 5.0, fiberPer100g = 1.0,
            defaultPortionLabel = "scoop", defaultPortionGrams = 30.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Chicken Breast (Raw)",
            nameDe = "Hähnchenbrustfilet (roh)",
            aliasesCsv = "hahn,chicken,cb,haehnchen,putenbrust",
            kcalPer100g = 110.0, proteinPer100g = 23.0, carbsPer100g = 0.0, fatPer100g = 1.5, fiberPer100g = 0.0,
            defaultPortionLabel = "fillet", defaultPortionGrams = 180.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Chicken Egg (Medium)",
            nameDe = "Hühnerei (Größe M)",
            aliasesCsv = "ei,egg,eggs,eier",
            kcalPer100g = 143.0, proteinPer100g = 12.6, carbsPer100g = 0.7, fatPer100g = 9.5, fiberPer100g = 0.0,
            defaultPortionLabel = "piece", defaultPortionGrams = 58.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Egg Whites (Liquid)",
            nameDe = "Eiklar / Eiweiß",
            aliasesCsv = "ew,eiklar,eggwhite",
            kcalPer100g = 52.0, proteinPer100g = 10.9, carbsPer100g = 0.7, fatPer100g = 0.2, fiberPer100g = 0.0,
            defaultPortionLabel = "100g", defaultPortionGrams = 100.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Potatoes (Raw / Boiled)",
            nameDe = "Kartoffeln (festkochend)",
            aliasesCsv = "kart,potato,potatoes,kartoffel,kartoffeln",
            kcalPer100g = 73.0, proteinPer100g = 2.0, carbsPer100g = 15.4, fatPer100g = 0.1, fiberPer100g = 2.1,
            defaultPortionLabel = "medium", defaultPortionGrams = 150.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Basmati Rice (Dry)",
            nameDe = "Basmatireis (ungekocht)",
            aliasesCsv = "reis,rice,basmati",
            kcalPer100g = 350.0, proteinPer100g = 7.5, carbsPer100g = 77.5, fatPer100g = 0.6, fiberPer100g = 1.4,
            defaultPortionLabel = "portion (75g)", defaultPortionGrams = 75.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Basmati Rice (Cooked)",
            nameDe = "Basmatireis (gekocht)",
            aliasesCsv = "reisc,ricec,cookedrice",
            kcalPer100g = 128.0, proteinPer100g = 2.7, carbsPer100g = 28.0, fatPer100g = 0.3, fiberPer100g = 0.4,
            defaultPortionLabel = "bowl (150g)", defaultPortionGrams = 150.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Cottage Cheese (Low-Fat)",
            nameDe = "Körniger Frischkäse (light)",
            aliasesCsv = "cc,kfk,cottage,frischkaese",
            kcalPer100g = 82.0, proteinPer100g = 13.0, carbsPer100g = 2.5, fatPer100g = 2.2, fiberPer100g = 0.0,
            defaultPortionLabel = "cup (200g)", defaultPortionGrams = 200.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Harzer Cheese",
            nameDe = "Harzer Käse / Handkäse",
            aliasesCsv = "harzer,handkaese",
            kcalPer100g = 126.0, proteinPer100g = 30.0, carbsPer100g = 0.5, fatPer100g = 0.5, fiberPer100g = 0.0,
            defaultPortionLabel = "roll (50g)", defaultPortionGrams = 50.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Canned Tuna (in Water)",
            nameDe = "Thunfisch im eigenen Saft",
            aliasesCsv = "tuna,thun,thunfisch",
            kcalPer100g = 108.0, proteinPer100g = 25.0, carbsPer100g = 0.0, fatPer100g = 0.8, fiberPer100g = 0.0,
            defaultPortionLabel = "can (150g)", defaultPortionGrams = 150.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Salmon Fillet (Raw)",
            nameDe = "Lachsfilet",
            aliasesCsv = "lachs,salmon",
            kcalPer100g = 206.0, proteinPer100g = 20.0, carbsPer100g = 0.0, fatPer100g = 13.5, fiberPer100g = 0.0,
            defaultPortionLabel = "fillet (125g)", defaultPortionGrams = 125.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Lean Ground Beef (5% Fat)",
            nameDe = "Rinderhackfleisch fettreduziert",
            aliasesCsv = "beef,hack,rind",
            kcalPer100g = 137.0, proteinPer100g = 21.0, carbsPer100g = 0.0, fatPer100g = 5.5, fiberPer100g = 0.0,
            defaultPortionLabel = "portion (150g)", defaultPortionGrams = 150.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Tofu (Firm, Natural)",
            nameDe = "Tofu Natur",
            aliasesCsv = "tofu",
            kcalPer100g = 135.0, proteinPer100g = 14.5, carbsPer100g = 1.5, fatPer100g = 7.5, fiberPer100g = 1.2,
            defaultPortionLabel = "block (200g)", defaultPortionGrams = 200.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Red Lentils (Dry)",
            nameDe = "Rote Linsen (trocken)",
            aliasesCsv = "linsen,lentils",
            kcalPer100g = 340.0, proteinPer100g = 25.0, carbsPer100g = 52.0, fatPer100g = 1.5, fiberPer100g = 11.0,
            defaultPortionLabel = "portion (70g)", defaultPortionGrams = 70.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Chickpeas (Canned, Drained)",
            nameDe = "Kichererbsen (Abtropfgewicht)",
            aliasesCsv = "kicher,chickpeas",
            kcalPer100g = 122.0, proteinPer100g = 6.5, carbsPer100g = 17.0, fatPer100g = 2.0, fiberPer100g = 5.5,
            defaultPortionLabel = "half can (120g)", defaultPortionGrams = 120.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Whole-Grain Rye Bread",
            nameDe = "Vollkornbrot (Roggen)",
            aliasesCsv = "brot,bread,vkb",
            kcalPer100g = 215.0, proteinPer100g = 6.5, carbsPer100g = 39.0, fatPer100g = 1.5, fiberPer100g = 8.0,
            defaultPortionLabel = "slice", defaultPortionGrams = 55.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Broccoli",
            nameDe = "Brokkoli",
            aliasesCsv = "broc,brokkoli",
            kcalPer100g = 34.0, proteinPer100g = 2.8, carbsPer100g = 4.0, fatPer100g = 0.4, fiberPer100g = 2.6,
            defaultPortionLabel = "bowl (200g)", defaultPortionGrams = 200.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Spinach (Fresh or Frozen)",
            nameDe = "Blattspinat",
            aliasesCsv = "spinat,spinach",
            kcalPer100g = 23.0, proteinPer100g = 2.9, carbsPer100g = 1.4, fatPer100g = 0.4, fiberPer100g = 2.2,
            defaultPortionLabel = "portion (150g)", defaultPortionGrams = 150.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Cucumber",
            nameDe = "Salatgurke",
            aliasesCsv = "gurke,cucumber",
            kcalPer100g = 14.0, proteinPer100g = 0.6, carbsPer100g = 2.2, fatPer100g = 0.2, fiberPer100g = 0.7,
            defaultPortionLabel = "half (200g)", defaultPortionGrams = 200.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Bell Pepper (Red)",
            nameDe = "Paprika (rot)",
            aliasesCsv = "paprika,pepper",
            kcalPer100g = 35.0, proteinPer100g = 1.0, carbsPer100g = 6.0, fatPer100g = 0.3, fiberPer100g = 2.1,
            defaultPortionLabel = "piece", defaultPortionGrams = 150.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Tomatoes",
            nameDe = "Tomaten",
            aliasesCsv = "tomate,tomato",
            kcalPer100g = 18.0, proteinPer100g = 0.9, carbsPer100g = 2.6, fatPer100g = 0.2, fiberPer100g = 1.2,
            defaultPortionLabel = "piece", defaultPortionGrams = 100.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Carrots",
            nameDe = "Karotten / Möhren",
            aliasesCsv = "karotte,carrot,moehre",
            kcalPer100g = 39.0, proteinPer100g = 0.9, carbsPer100g = 6.8, fatPer100g = 0.2, fiberPer100g = 2.8,
            defaultPortionLabel = "piece", defaultPortionGrams = 80.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Apple",
            nameDe = "Apfel",
            aliasesCsv = "apfel,apple",
            kcalPer100g = 54.0, proteinPer100g = 0.3, carbsPer100g = 12.0, fatPer100g = 0.2, fiberPer100g = 2.4,
            defaultPortionLabel = "piece", defaultPortionGrams = 160.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Banana",
            nameDe = "Banane",
            aliasesCsv = "banane,banana",
            kcalPer100g = 89.0, proteinPer100g = 1.1, carbsPer100g = 20.0, fatPer100g = 0.3, fiberPer100g = 2.6,
            defaultPortionLabel = "piece", defaultPortionGrams = 120.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Frozen Berries Mix",
            nameDe = "Beerenmischung (TK)",
            aliasesCsv = "beeren,berries",
            kcalPer100g = 45.0, proteinPer100g = 1.0, carbsPer100g = 7.5, fatPer100g = 0.4, fiberPer100g = 4.5,
            defaultPortionLabel = "handful (100g)", defaultPortionGrams = 100.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Milk (1.5% Low-Fat)",
            nameDe = "Fettarme Milch 1,5%",
            aliasesCsv = "milch,milk",
            kcalPer100g = 47.0, proteinPer100g = 3.4, carbsPer100g = 4.8, fatPer100g = 1.5, fiberPer100g = 0.0,
            defaultPortionLabel = "glass (250ml)", defaultPortionGrams = 250.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Unsweetened Soy Milk",
            nameDe = "Sojadrink ungesüßt",
            aliasesCsv = "soja,soymilk",
            kcalPer100g = 33.0, proteinPer100g = 3.3, carbsPer100g = 0.5, fatPer100g = 1.8, fiberPer100g = 0.6,
            defaultPortionLabel = "glass (250ml)", defaultPortionGrams = 250.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Olive Oil",
            nameDe = "Olivenöl",
            aliasesCsv = "oil,oel,olivenoel",
            kcalPer100g = 884.0, proteinPer100g = 0.0, carbsPer100g = 0.0, fatPer100g = 100.0, fiberPer100g = 0.0,
            defaultPortionLabel = "tbsp (10g)", defaultPortionGrams = 10.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Peanut Butter (100%)",
            nameDe = "Erdnussmus (100%)",
            aliasesCsv = "pb,erdnuss,erdnussmus",
            kcalPer100g = 605.0, proteinPer100g = 26.0, carbsPer100g = 12.0, fatPer100g = 49.0, fiberPer100g = 8.0,
            defaultPortionLabel = "tbsp (15g)", defaultPortionGrams = 15.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Chia Seeds",
            nameDe = "Chiasamen",
            aliasesCsv = "chia",
            kcalPer100g = 486.0, proteinPer100g = 16.5, carbsPer100g = 8.0, fatPer100g = 31.0, fiberPer100g = 34.0,
            defaultPortionLabel = "tbsp (15g)", defaultPortionGrams = 15.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Honey",
            nameDe = "Honig",
            aliasesCsv = "honig,honey",
            kcalPer100g = 304.0, proteinPer100g = 0.3, carbsPer100g = 82.0, fatPer100g = 0.0, fiberPer100g = 0.0,
            defaultPortionLabel = "tsp (10g)", defaultPortionGrams = 10.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Pasta (Dry, Durum Wheat)",
            nameDe = "Nudeln (Hartweizen, roh)",
            aliasesCsv = "pasta,nudeln",
            kcalPer100g = 355.0, proteinPer100g = 12.0, carbsPer100g = 71.0, fatPer100g = 1.5, fiberPer100g = 3.0,
            defaultPortionLabel = "portion (100g)", defaultPortionGrams = 100.0,
            isSolverStaple = false, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Greek Yogurt (2% Fat)",
            nameDe = "Griechischer Joghurt 2%",
            aliasesCsv = "gy,joghurt,yogurt",
            kcalPer100g = 73.0, proteinPer100g = 9.0, carbsPer100g = 4.0, fatPer100g = 2.0, fiberPer100g = 0.0,
            defaultPortionLabel = "bowl (200g)", defaultPortionGrams = 200.0,
            isSolverStaple = true, source = "SEED"
        ),
        FoodItemEntity(
            nameEn = "Black Coffee",
            nameDe = "Kaffee schwarz",
            aliasesCsv = "kaffee,coffee",
            kcalPer100g = 2.0, proteinPer100g = 0.1, carbsPer100g = 0.0, fatPer100g = 0.0, fiberPer100g = 0.0,
            defaultPortionLabel = "mug (250ml)", defaultPortionGrams = 250.0,
            isSolverStaple = false, source = "SEED"
        )
    )
}
