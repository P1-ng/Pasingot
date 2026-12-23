package com.pasingot.app.data

import com.pasingot.app.model.Food

/** Typical home or eatery portions. Real dishes vary, so these are rough estimates. */
object Foods {
    val all: List<Food> = listOf(
        // Rice, bread, noodles
        Food("White rice", "1 cup", 205), Food("Brown rice", "1 cup", 215), Food("Garlic rice (sinangag)", "1 cup", 260),
        Food("Corn rice (mais)", "1 cup", 180), Food("Puso (hanging rice)", "1 piece", 150),
        Food("Pandesal", "1 piece", 100), Food("White bread", "1 slice", 75), Food("Wheat bread", "1 slice", 80),
        Food("Oatmeal, cooked", "1 cup", 155), Food("Pancit canton", "1 cup", 300), Food("Pancit bihon", "1 cup", 250),
        Food("Instant noodles", "1 pack", 270), Food("Spaghetti, Filipino style", "1 cup", 330), Food("Champorado", "1 cup", 260),
        Food("Arroz caldo", "1 cup", 220), Food("Pasta with tomato sauce", "1 cup", 250), Food("Tortilla wrap", "1 piece", 145),
        // Filipino dishes
        Food("Chicken adobo", "1 cup", 350), Food("Pork adobo", "1 cup", 450), Food("Pork sinigang", "1 cup", 280),
        Food("Fish sinigang", "1 cup", 160), Food("Chicken tinola", "1 cup", 210), Food("Beef nilaga", "1 cup", 280),
        Food("Kare-kare", "1 cup", 400), Food("Menudo", "1 cup", 330), Food("Pork humba", "1 cup", 480),
        Food("Lechon", "100 g", 390), Food("Lechon kawali", "100 g", 430), Food("Sisig", "1 cup", 480),
        Food("Pork barbecue", "1 stick", 150), Food("Chicken inasal", "1 leg", 320), Food("Longganisa", "1 piece", 140),
        Food("Tapa", "100 g", 240), Food("Tocino", "100 g", 290), Food("Lumpiang shanghai", "1 piece", 55),
        Food("Ginataang gulay", "1 cup", 210), Food("Pinakbet", "1 cup", 140), Food("Monggo (mung beans)", "1 cup", 230),
        Food("Chop suey", "1 cup", 150), Food("Tortang talong", "1 piece", 170), Food("Utan bisaya", "1 cup", 70),
        Food("Kinilaw", "1 cup", 190), Food("Laing", "1 cup", 280), Food("Dinuguan", "1 cup", 320),
        // Fish, meat, eggs, protein
        Food("Fried bangus", "1 piece", 250), Food("Grilled tilapia", "1 piece", 170), Food("Fried galunggong", "1 piece", 140),
        Food("Canned tuna in oil", "1 small can", 200), Food("Canned tuna in water", "1 small can", 110), Food("Canned sardines", "1 can", 210),
        Food("Grilled salmon", "100 g", 205), Food("Shrimp, cooked", "100 g", 100), Food("Chicken breast, grilled", "100 g", 165),
        Food("Fried chicken", "1 piece", 290), Food("Ground beef, cooked", "100 g", 250), Food("Steak", "100 g", 250),
        Food("Pork chop, fried", "1 piece", 300), Food("Hotdog", "1 piece", 150), Food("Corned beef", "100 g", 230),
        Food("Boiled egg", "1 egg", 75), Food("Fried egg", "1 egg", 95), Food("Tofu", "100 g", 120),
        Food("Whey protein", "1 scoop", 120), Food("Greek yogurt, plain", "1 cup", 150),
        // Fruit and vegetables
        Food("Banana", "1 medium", 105), Food("Mango", "1 medium", 200), Food("Papaya", "1 cup", 60),
        Food("Pineapple", "1 cup", 80), Food("Watermelon", "1 cup", 45), Food("Apple", "1 medium", 95),
        Food("Orange", "1 medium", 65), Food("Avocado", "half", 160), Food("Kamote (sweet potato)", "1 medium", 115),
        Food("Boiled corn", "1 ear", 100), Food("Green salad, no dressing", "1 bowl", 35), Food("Salad dressing", "2 tablespoons", 130),
        // Snacks and sweets
        Food("Banana cue", "1 stick", 250), Food("Turon", "1 piece", 200), Food("Kakanin (biko)", "1 slice", 270),
        Food("Halo-halo", "1 glass", 390), Food("Leche flan", "1 slice", 220), Food("Ice cream", "1 cup", 270),
        Food("Siomai", "4 pieces", 200), Food("Siopao", "1 piece", 300), Food("Balut", "1 egg", 185),
        Food("Fish balls", "10 pieces", 160), Food("Potato chips", "1 small bag", 160), Food("French fries", "medium", 340),
        Food("Peanuts", "1 handful", 165), Food("Peanut butter", "1 tablespoon", 95), Food("Chocolate bar", "1 bar", 230),
        Food("Cookies", "2 pieces", 150), Food("Doughnut", "1 piece", 260),
        // Meals out
        Food("Burger", "1 piece", 350), Food("Cheeseburger, large", "1 piece", 550), Food("Pizza", "1 slice", 285),
        Food("Chicken sandwich", "1 piece", 430),
        // Drinks
        Food("Black coffee", "1 cup", 5), Food("3-in-1 coffee", "1 sachet", 90), Food("Milk", "1 cup", 150),
        Food("Milo drink", "1 cup", 150), Food("Milk tea with pearls", "1 medium", 400), Food("Buko juice", "1 glass", 60),
        Food("Soft drink", "1 can", 140), Food("Fruit juice", "1 glass", 115), Food("Beer", "1 bottle", 145),
    )
}
