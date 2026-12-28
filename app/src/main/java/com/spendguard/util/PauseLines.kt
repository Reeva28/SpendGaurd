package com.spendguard.util

import android.content.Context
import kotlin.random.Random

/**
 * Short "take a pause" one-liners shown on the spend pop-up: Hinglish + English, flirty or sarcastic.
 *
 * A shuffle bag picks them: every line is shown once, in random order, before any line repeats,
 * and a new round never starts with the line that ended the previous one.
 */
object PauseLines {
    val all: List<String> = listOf(
        "Paisa tu bhar raha hai, baap nahi.",
        "Bas udaate hi rehna.",
        "Salary aayi nahi, kharche shuru.",
        "Bhook hai ya bas boredom? Sach bata.",
        "Mummy ne khana banaya hai, ek baar puch le.",
        "Wallet ro raha hai, sun raha hai na?",
        "Cute ho, par itna kharcha cute nahi.",
        "Dil toh pagal hai, par card nahi hona chahiye.",
        "Itni shopping? Shaadi hai kya?",
        "Month end aa raha hai, yaad hai na?",
        "Ek aur order, aur Sharma ji ka beta aage nikal gaya.",
        "Sale dekh ke pighal gaye? Classic.",
        "Wah, kya baat hai. Ameer log.",
        "Budget ne \"no\" bola tha. Tune suna?",
        "Kal se pakka bachat karega, haina?",
        "Fridge mein kuch hai, ek baar dekh toh le.",
        "Iss mahine ka \"last order\" kitni baar hoga?",
        "Arre ruk ja re baba.",
        "Reward points se ghar nahi chalta.",
        "Free delivery ke chakkar mein 500 ka order?",
        "Ye zaroori hai ya bas dil aa gaya?",
        "Itna toh crush pe bhi nahi lutaya.",
        "Bank balance: \"Main bhi insaan hoon.\"",
        "Paise ped pe nahi ugte, boss.",
        "Teri EMI bhi tujhe dekh rahi hai.",
        "Bhai, ghar ka khana bhi exist karta hai.",
        "Kharcha hi karna hai toh SIP mein kar.",
        "Chal, aaj ke liye itna hi. Bye bye cart.",
        "Phir aa gaye? Itni yaad aati hai meri?",
        "Add to cart is free. Paying isn't.",
        "Today's want, tomorrow's EMI?",
        "Oh, back again? Missed me or the discounts?",
        "Darling, the cart can wait. Can you?",
        "You're cute when you close the app.",
        "Close the app. I'll be so proud of you.",
        "Retail therapy is still not therapy.",
        "Your savings account just fainted.",
        "Delivery fee + platform fee + tip. Worth it, hero?",
        "Limited-time offer? So is your salary.",
        "Cart full, savings null.",
        "Swipe less, save more, stay hot.",
        "I'd stop you, but you never listen anyway.",
        "Late-night cravings never check your budget.",
        "Sleep on it. The cart will wait, I promise.",
        "You don't need it. You want it. Big difference.",
        "Your wallet would like a word.",
        "Bold of you to shop with that balance.",
        "Treat yourself? You did. Yesterday. Twice.",
        "Hungry, or just bored? Be honest, babe.",
        "Mood bad? Take a walk, not a cart.",
        // ---- Round two ----
        "Kitna khayega yaar? Pet hai ya godown?",
        "Paise kamane mein mehnat lagti hai, udaane mein nahi.",
        "Abhi toh mahina shuru hua hai, bhai.",
        "Itna order karega toh delivery wala dost ban jayega.",
        "Sapne bade, balance chhota.",
        "Tera cart dekh ke toh Ambani bhi sharma jaye.",
        "Thoda sabar kar, discount bhaag nahi raha.",
        "Ruk ja, soch le, phir bhi karna hai toh kar le.",
        "Jitna tu order karta hai, utna toh main sochta bhi nahi.",
        "Mujhe chhod ke ja raha hai? Cart ke liye?",
        "Shopping se dil bhar gaya? Nahi? Socha hi tha.",
        "Kharcha tera, tension meri.",
        "Ye wali bhi chahiye? Pichhli wali abhi tak packed hai.",
        "Itni jaldi kya hai, sale kal bhi hogi.",
        "Raat ke 2 baje bhook? Ya bas aadat?",
        "Bachat karna cool hai, trust me.",
        "Aaj nahi khareedega toh duniya khatam nahi hogi.",
        "Order karne se pehle ek baar pocket se pooch le.",
        "Tu toh regular customer ban gaya, badhai ho.",
        "Lagta hai credit card se pyaar ho gaya hai.",
        "Khud pe kharcha kar, par itna bhi nahi.",
        "Itna khaana mangwaya, gym bhi join kar le.",
        "Tera wallet bhi chhutti maang raha hai.",
        "Zara thehro, ye dil ka nahi, card ka maamla hai.",
        "Hum toh bas keh rahe the... baaki teri marzi.",
        "Is it love, or is it just 40% off?",
        "Your cart is giving main character. Your bank isn't.",
        "Bestie, we talked about this.",
        "Cancel the order, not the vibe.",
        "Spend like nobody's watching? I'm watching.",
        "You had me at \"close the app\".",
        "New cart, who dis?",
        "Your future self is texting: \"why?\"",
        "Wow, another order. Groundbreaking.",
        "Plot twist: you don't need it.",
        "Be honest, you'll forget it by Friday.",
        "Save money, then flex the savings.",
        "Checkout is not a personality trait.",
        "Cute cart. Shame about the balance.",
        "You're one tap away from regret.",
        "Hydrate before you shop-procrastinate.",
        "Your goals called. They're feeling ignored.",
        "Stay mysterious. Don't place the order.",
        "Is this a need or a 2 a.m. decision?",
        "You and this cart? I'm a little jealous.",
        "Discounts come back. Money doesn't.",
        "Ordering again? Commitment issues much?",
        "Your budget is crying in the corner.",
        "Take a breath. You're hotter when you save.",
        "Go on, prove me wrong. Close the app.",
    )

    /** Shuffle-bag state: the order of line indices for this round, and how many have been shown. */
    data class Bag(val order: List<Int>, val pos: Int)

    /** Returns the line index to show now and the bag to store for next time. */
    fun next(bag: Bag?, random: Random = Random.Default): Pair<Int, Bag> {
        val valid = bag != null && bag.order.size == all.size && bag.order.toSet() == all.indices.toSet()
        val current = if (valid && bag!!.pos < bag.order.size) bag else newBag(random, avoidFirst = bag?.order?.lastOrNull())
        return current.order[current.pos] to current.copy(pos = current.pos + 1)
    }

    private fun newBag(random: Random, avoidFirst: Int?): Bag {
        var order = all.indices.shuffled(random)
        if (order.size > 1 && order.first() == avoidFirst) order = order.drop(1) + order.first()
        return Bag(order, 0)
    }

    /** Picks the next line and remembers the bag on the phone. */
    fun nextLine(context: Context): String {
        val prefs = context.getSharedPreferences("pause_lines", Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_ORDER, null)
            ?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?.let { Bag(it, prefs.getInt(KEY_POS, 0)) }
        val (index, bag) = next(saved)
        prefs.edit().putString(KEY_ORDER, bag.order.joinToString(",")).putInt(KEY_POS, bag.pos).apply()
        return all[index]
    }

    private const val KEY_ORDER = "order"
    private const val KEY_POS = "pos"
}
