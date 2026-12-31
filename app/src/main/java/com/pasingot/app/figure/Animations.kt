package com.pasingot.app.figure

/** Every movement the figure can perform. See [Pose] for the coordinate rules. */
object Moves {
    private val floorR = At(60f, 3f)
    private val armsDown = Ang(-94f, -82f)

    private fun p(
        x: Float, y: Float, torso: Float = 90f,
        arms: Limb = armsDown, armL: Limb = arms,
        legs: Limb = floorR, legL: Limb = legs,
        head: Float = torso, curve: Float = 0f, toe: Float = 0f, toeL: Float = toe,
    ) = Pose(Pt(x, y), torso, head, curve, arms, armL, legs, legL, toe, toeL)

    private fun loop(vararg keys: Pair<Pose, Int>, front: Boolean = false, held: Held = Held.NONE, prop: Prop? = null) =
        Anim(keys.map { Key(it.first, it.second) }, front, held, prop)

    private val stand = p(60f, 43f)

    // ---- Cardio ----
    private val jackIn = p(60f, 43f, arms = Ang(-80f, -84f), armL = Ang(-100f, -96f), legs = At(64f, 3f), legL = At(56f, 3f))
    private val jackAir = p(60f, 49f, arms = Ang(0f, 10f), armL = Ang(-180f, -190f), legs = At(73f, 11f), legL = At(47f, 11f))
    private val jackOut = p(60f, 39f, arms = Ang(62f, 78f), armL = Ang(-242f, -258f), legs = At(80f, 3f), legL = At(40f, 3f))
    val jack = loop(jackIn to 260, jackAir to 220, jackOut to 260, jackAir to 220, front = true)

    private val sideR = p(66f, 40f, arms = Ang(5f, 5f), armL = Ang(-185f, -185f), legs = At(84f, 3f), legL = At(56f, 3f))
    private val sideL = p(54f, 40f, arms = Ang(5f, 5f), armL = Ang(-185f, -185f), legs = At(64f, 3f), legL = At(36f, 3f))
    val stepJack = loop(jackIn to 550, sideR to 550, jackIn to 550, sideL to 550, front = true)

    private fun kneeUp(right: Boolean, hipY: Float, lift: Float): Pose {
        val up = At(73f, lift)
        val down = At(60f, hipY - 40f)
        val fwd = Ang(-55f, 35f)
        val back = Ang(-128f, -50f)
        return p(
            60f, hipY, 88f, arms = if (right) back else fwd, armL = if (right) fwd else back,
            legs = if (right) up else down, legL = if (right) down else up,
        )
    }
    val march = loop(kneeUp(true, 43f, 27f) to 420, stand to 380, kneeUp(false, 43f, 27f) to 420, stand to 380)
    val highKnees = loop(kneeUp(true, 46f, 33f) to 290, kneeUp(false, 46f, 33f) to 290)

    private fun heelUp(right: Boolean): Pose {
        val up = At(45f, 31f)
        val down = At(60f, 4f)
        val fwd = Ang(-55f, 35f)
        val back = Ang(-128f, -50f)
        return p(
            60f, 44f, 86f, arms = if (right) back else fwd, armL = if (right) fwd else back,
            legs = if (right) up else down, legL = if (right) down else up,
            toe = if (right) 100f else 0f, toeL = if (right) 0f else 100f,
        )
    }
    val buttKicks = loop(heelUp(true) to 320, heelUp(false) to 320)

    // ---- Outside ----
    private val swingFwd = Ang(-62f, -20f)
    private val swingBack = Ang(-122f, -88f)
    private fun stride(rightFront: Boolean) = p(
        60f, 41f, 88f, arms = if (rightFront) swingBack else swingFwd, armL = if (rightFront) swingFwd else swingBack,
        legs = if (rightFront) At(73f, 4f) else At(46f, 8f), legL = if (rightFront) At(46f, 8f) else At(73f, 4f),
        toe = if (rightFront) 18f else -45f, toeL = if (rightFront) -45f else 18f,
    )
    private fun passing(rightDown: Boolean) = p(
        60f, 43f, 88f, legs = if (rightDown) At(60f, 3f) else At(55f, 12f), legL = if (rightDown) At(55f, 12f) else At(60f, 3f),
        toe = if (rightDown) 0f else -30f, toeL = if (rightDown) -30f else 0f,
    )
    val walk = loop(stride(true) to 280, passing(true) to 280, stride(false) to 280, passing(false) to 280)

    private val pumpFwd = Ang(-50f, 45f)
    private val pumpBack = Ang(-140f, -52f)
    private fun flight(rightFront: Boolean) = p(
        60f, 47f, 80f, arms = if (rightFront) pumpBack else pumpFwd, armL = if (rightFront) pumpFwd else pumpBack,
        legs = if (rightFront) At(79f, 19f) else At(37f, 23f), legL = if (rightFront) At(37f, 23f) else At(79f, 19f),
        toe = if (rightFront) 5f else -100f, toeL = if (rightFront) -100f else 5f,
    )
    private fun landing(rightDown: Boolean) = p(
        60f, 41f, 80f, arms = Ang(-95f, 0f), legs = if (rightDown) At(63f, 3f) else At(46f, 27f),
        legL = if (rightDown) At(46f, 27f) else At(63f, 3f), toe = if (rightDown) 0f else -120f, toeL = if (rightDown) -120f else 0f,
    )
    private fun running(ms: Int) = loop(flight(true) to ms, landing(true) to ms, flight(false) to ms, landing(false) to ms)
    val jog = running(210)
    val run = running(150)

    private fun pedal(dx: Float, dy: Float) = p(
        49f, 50f, 47f, arms = At(83f, 50f), legs = At(CRANK.x + dx, CRANK.y + dy), legL = At(CRANK.x - dx, CRANK.y - dy), head = 60f,
    )
    private fun riding(ms: Int) = loop(
        pedal(0f, 7f) to ms, pedal(7f, 0f) to ms, pedal(0f, -7f) to ms, pedal(-7f, 0f) to ms, prop = Bike,
    )
    val ride = riding(260)
    val rideHard = riding(170)

    private val guard = Ang(-55f, 75f)
    private fun box(r: Limb, l: Limb, x: Float = 58f) = p(x, 40f, 86f, arms = r, armL = l, legs = At(46f, 4f), legL = At(70f, 3f))
    val shadowBox = loop(
        box(guard, guard) to 260, box(guard, Ang(2f, 2f), 60f) to 240,
        box(guard, guard) to 260, box(Ang(2f, 2f), guard, 62f) to 240,
    )

    // ---- Legs ----
    private val squatDown = p(45f, 23f, 60f, arms = Ang(0f, 4f))
    val squat = loop(stand to 1000, squatDown to 1000)
    val chairSquat = loop(
        p(60f, 43f, arms = Ang(-60f, -20f)) to 1200, p(41f, 27f, 68f, arms = Ang(-10f, 0f)) to 1200,
        prop = Chair(24f, 48f, true),
    )
    val squatJump = loop(
        squatDown.copy(armR = Ang(-130f, -110f), armL = Ang(-130f, -110f)) to 380,
        p(60f, 56f, arms = Ang(85f, 88f), legs = At(60f, 17f), toe = -55f) to 380,
        stand to 260,
    )
    fun goblet(held: Held) = loop(
        p(60f, 43f, arms = Ang(-78f, 50f), ) to 1100,
        p(45f, 23f, 64f, arms = Ang(-68f, 55f)) to 1100, held = held,
    )
    private fun sumo(y: Float) = p(60f, y, arms = At(62f, y + 14f), armL = At(58f, y + 14f), legs = At(84f, 3f), legL = At(36f, 3f))
    val sumoSquat = loop(sumo(36f) to 1000, sumo(20f) to 1000, front = true)

    private fun lunge(right: Boolean): Pose {
        val frontFoot = At(66f, 3f)
        val backFoot = At(26f, 7f)
        return p(
            52f, 26f, 86f, arms = Ang(-60f, 20f), legs = if (right) frontFoot else backFoot,
            legL = if (right) backFoot else frontFoot, toe = if (right) 0f else -50f, toeL = if (right) -50f else 0f,
        )
    }
    private val lungeTop = p(66f, 43f, legs = At(66f, 3f))
    val reverseLunge = loop(lungeTop to 850, lunge(true) to 850, lungeTop to 850, lunge(false) to 850)
    val splitSquat = loop(
        p(56f, 40f, 84f, legs = At(66f, 3f), legL = At(24f, 26f), toeL = 200f) to 1000,
        p(51f, 25f, 78f, legs = At(66f, 3f), legL = At(24f, 26f), toeL = 200f) to 1000,
        prop = Chair(8f, 28f, true),
    )
    val stepUp = loop(
        p(52f, 43f, legs = At(52f, 3f)) to 500,
        p(55f, 42f, 80f, arms = Ang(-60f, 0f), legs = At(76f, STEP_Y + 3), legL = At(52f, 3f)) to 700,
        p(76f, STEP_Y + 43, legs = At(76f, STEP_Y + 3)) to 700,
        p(55f, 42f, 80f, arms = Ang(-60f, 0f), legs = At(76f, STEP_Y + 3), legL = At(52f, 3f)) to 500,
        prop = Step(64f, 98f),
    )
    val calfRaise = loop(
        p(60f, 43f, arms = Ang(-75f, -60f)) to 800,
        p(61f, 49f, arms = Ang(-75f, -60f), legs = At(60f, 9f), toe = -52f) to 800,
    )
    val wallSit = loop(
        p(43f, 23f, arms = Ang(-65f, -10f), legs = At(63f, 3f)) to 1400,
        p(43f, 24f, arms = Ang(-65f, -10f), legs = At(63f, 3f)) to 1400,
        prop = Wall(37f, true),
    )
    fun hinge(held: Held) = loop(
        p(57f, 43f, legs = At(58f, 3f), arms = Ang(-90f)) to 1100,
        p(45f, 39f, 18f, legs = At(58f, 3f), arms = Ang(-92f), head = 28f) to 1100, held = held,
    )
    val swing = loop(
        p(46f, 37f, 25f, legs = At(58f, 3f), arms = Ang(-122f), head = 35f) to 600,
        p(58f, 43f, 92f, legs = At(58f, 3f), arms = Ang(0f)) to 600, held = Held.KETTLEBELL,
    )

    // ---- Glutes on the floor (lying on the back, head at the left) ----
    private val lieBent = p(66f, 6f, 180f, arms = Ang(-6f, -2f), legs = At(90f, 3f))
    private val bridgeUp = p(62f, 20f, 212.5f, head = 180f, arms = Ang(-6f, -2f), legs = At(88f, 3f))
    val bridge = loop(lieBent.copy(legR = At(88f, 3f), legL = At(88f, 3f)) to 1000, bridgeUp to 1000)
    val singleBridge = loop(
        p(66f, 6f, 180f, arms = Ang(-6f, -2f), legs = At(88f, 3f), legL = Ang(38f), toeL = 90f) to 1000,
        bridgeUp.copy(legL = Ang(32f), toeL = 90f) to 1000,
    )
    val hamSlide = loop(
        bridgeUp.copy(legR = At(84f, 3f), legL = At(84f, 3f), toeR = 60f, toeL = 60f) to 1200,
        p(65f, 13f, 196f, head = 180f, arms = Ang(-6f, -2f), legs = At(103f, 4f), toe = 70f) to 1200,
        held = Held.NONE,
    )

    // ---- Pushing ----
    private fun plankPose(footX: Float, footY: Float, angle: Float, hand: Limb): Pose {
        val r = angle * Math.PI / 180
        return p(
            footX + 40f * Math.cos(r).toFloat(), footY + 40f * Math.sin(r).toFloat(), angle,
            arms = hand, legs = At(footX, footY), head = angle + 8f, toe = -75f,
        )
    }
    val pushup = loop(plankPose(20f, 6f, 20.5f, At(81f, 2.5f)) to 900, plankPose(20f, 6f, 5f, At(81f, 2.5f)) to 900)
    val inclinePushup = loop(
        plankPose(24f, 6f, 41f, At(80f, SEAT_Y + 2)) to 1000, plankPose(24f, 6f, 28f, At(80f, SEAT_Y + 2)) to 1000,
        prop = Chair(76f, 100f, false),
    )
    val declinePushup = loop(
        plankPose(22f, SEAT_Y + 5, 0f, At(86f, 2.5f)) to 1000, plankPose(22f, SEAT_Y + 5, -13f, At(86f, 2.5f)) to 1000,
        prop = Chair(8f, 27f, true),
    )
    private fun kneePose(angle: Float): Pose {
        val r = angle * Math.PI / 180
        return p(
            40f + 20f * Math.cos(r).toFloat(), 4f + 20f * Math.sin(r).toFloat(), angle,
            arms = At(79f, 2.5f), legs = Ang(180f + angle, 160f), head = angle + 6f, toe = 120f,
        )
    }
    val kneePushup = loop(kneePose(32f) to 950, kneePose(9f) to 950)
    private fun wallLean(angle: Float): Pose {
        val r = angle * Math.PI / 180
        return p(
            52f + 40f * Math.cos(r).toFloat(), 3f + 40f * Math.sin(r).toFloat(), angle,
            arms = At(94f, 62f), legs = At(52f, 3f),
        )
    }
    val wallPushup = loop(wallLean(75f) to 1000, wallLean(62f) to 1000, prop = Wall(97f, false))
    val pikePushup = loop(
        p(51f, 41f, -36f, arms = At(82f, 2.5f), legs = At(36f, 5f), toe = -50f, head = -50f) to 1000,
        p(54f, 38f, -44f, arms = At(82f, 2.5f), legs = At(36f, 5f), toe = -50f, head = -62f) to 1000,
    )
    val chairDip = loop(
        p(51f, 26f, 88f, arms = At(44f, SEAT_Y + 2), legs = At(86f, 3f), toe = 40f) to 950,
        p(53f, 13f, 86f, arms = At(44f, SEAT_Y + 2), legs = At(86f, 3f), toe = 40f) to 950,
        prop = Chair(24f, 46f, true),
    )
    fun press(held: Held) = loop(
        p(60f, 43f, arms = Ang(-62f, 82f)) to 900, p(60f, 43f, arms = Ang(84f, 92f)) to 900, held = held,
    )
    fun floorPress(held: Held) = loop(
        lieBent.copy(armR = Ang(12f, 88f), armL = Ang(12f, 88f)) to 950,
        lieBent.copy(armR = Ang(88f, 90f), armL = Ang(88f, 90f)) to 950, held = held,
    )
    val bandPress = loop(
        p(66f, 41f, 86f, arms = Ang(-125f, 0f), legs = At(76f, 3f), legL = At(54f, 4f)) to 900,
        p(66f, 41f, 86f, arms = Ang(-2f, 0f), legs = At(76f, 3f), legL = At(54f, 4f)) to 900,
        held = Held.BAND, prop = Anchor(8f, 60f),
    )
    fun lateralRaise(held: Held) = loop(
        jackIn.copy(armR = Ang(-80f, -84f), armL = Ang(-100f, -96f)) to 1000,
        jackIn.copy(armR = Ang(-4f, -4f), armL = Ang(-176f, -176f)) to 1000, front = true, held = held,
    )

    // ---- Pulling ----
    private fun rowPose(arm: Limb) = p(48f, 37f, 25f, arms = arm, legs = At(56f, 3f), head = 32f)
    fun row(held: Held) = loop(rowPose(Ang(-90f)) to 900, rowPose(Ang(-178f, -84f)) to 900, held = held)
    val bandRow = loop(
        p(52f, 42f, 88f, arms = Ang(-4f, 0f), legs = At(56f, 3f)) to 900,
        p(52f, 42f, 92f, arms = Ang(-130f, 2f), legs = At(56f, 3f)) to 900,
        held = Held.BAND, prop = Anchor(118f, 63f),
    )
    private fun wide(r: Limb, l: Limb) = jackIn.copy(armR = r, armL = l)
    val pullApart = loop(
        wide(Ang(-62f, 78f), Ang(-118f, -258f)) to 900, wide(Ang(-6f, 2f), Ang(-174f, -182f)) to 900,
        front = true, held = Held.BAND,
    )
    val towelPulldown = loop(
        wide(Ang(62f, 86f), Ang(-242f, -266f)) to 1000, wide(Ang(-58f, 84f), Ang(-122f, -264f)) to 1000,
        front = true, held = Held.TOWEL,
    )
    fun curl(held: Held) = loop(
        p(60f, 43f, arms = Ang(-92f, -86f)) to 950, p(60f, 43f, arms = Ang(-86f, 62f)) to 950, held = held,
    )
    private val hangLegs = Ang(-82f, -112f)
    val pullUp = loop(
        p(60f, 48f, 90f, arms = At(61f, 98f), legs = hangLegs, toe = -80f) to 1100,
        p(58f, 65f, 84f, arms = At(61f, 98f), legs = hangLegs, toe = -80f) to 1100, prop = Bar(99f),
    )
    val deadHang = loop(
        p(59f, 48f, 88f, arms = At(61f, 98f), legs = hangLegs, toe = -80f) to 1500,
        p(61f, 48f, 92f, arms = At(61f, 98f), legs = hangLegs, toe = -80f) to 1500, prop = Bar(99f),
    )
    val kneeRaise = loop(
        p(60f, 48f, 90f, arms = At(61f, 98f), legs = Ang(-88f, -96f), toe = -70f) to 900,
        p(60f, 48f, 94f, arms = At(61f, 98f), legs = Ang(8f, -80f), toe = -40f) to 900, prop = Bar(99f),
    )

    // ---- Core ----
    val plank = loop(
        plankPose(18f, 6f, 9f, Ang(-90f, 0f)) to 1500,
        plankPose(18f, 6f, 9.8f, Ang(-90f, 0f)) to 1500,
    )
    val sidePlank = loop(
        plankPose(18f, 5f, 10.5f, Ang(98f)).copy(armL = Ang(-90f, 0f), toeR = -20f, toeL = -20f) to 1500,
        plankPose(18f, 5f, 9.6f, Ang(94f)).copy(armL = Ang(-90f, 0f), toeR = -20f, toeL = -20f) to 1500,
    )
    private fun climb(right: Boolean): Pose {
        val base = plankPose(20f, 6f, 20.5f, At(81f, 2.5f)).copy(hip = Pt(57f, 25f), torso = 11f, head = 18f)
        val inLeg = At(64f, 8f)
        return if (right) base.copy(legR = inLeg, toeR = -40f) else base.copy(legL = inLeg, toeL = -40f)
    }
    val mountainClimber = loop(climb(true) to 360, climb(false) to 360)
    private val crouch = p(42f, 26f, 6f, arms = At(68f, 2.5f), legs = At(50f, 4f), toe = -20f)
    val burpee = loop(
        p(50f, 43f, legs = At(50f, 3f)) to 420, crouch to 380,
        plankPose(8f, 6f, 20.5f, At(68f, 2.5f)) to 460, crouch to 380,
        p(50f, 55f, arms = Ang(84f, 88f), legs = At(50f, 16f), toe = -55f) to 380,
    )
    private val lieHead = p(66f, 6f, 180f, arms = At(33f, 10f), legs = At(88f, 3f), head = 172f)
    val crunch = loop(
        lieHead to 900,
        p(66f, 6f, 156f, arms = At(37f, 25f), legs = At(88f, 3f), head = 132f, curve = 2.5f) to 900,
    )
    private fun bike(right: Boolean): Pose {
        val near = Ang(112f, 8f)
        val far = Ang(16f, 14f)
        return p(
            62f, 6f, 154f, arms = At(33f, 24f), head = 132f, curve = 2f,
            legs = if (right) near else far, legL = if (right) far else near, toe = 60f,
        )
    }
    val bicycle = loop(bike(true) to 750, bike(false) to 750)
    private fun lieLegs(r: Float, l: Float = r) = p(58f, 6f, 180f, arms = Ang(-6f, -2f), legs = Ang(r), legL = Ang(l), toe = r + 50f, toeL = l + 50f)
    val legRaise = loop(lieLegs(6f) to 1100, lieLegs(84f) to 1100)
    val flutter = loop(lieLegs(10f, 28f) to 350, lieLegs(28f, 10f) to 350)
    private val bugBase = p(58f, 6f, 180f, arms = Ang(90f), legs = Ang(92f, 2f), toe = 80f)
    val deadBug = loop(
        bugBase to 900, bugBase.copy(armR = Ang(164f), legL = Ang(12f, 10f)) to 900,
        bugBase to 900, bugBase.copy(armL = Ang(164f), legR = Ang(12f, 10f)) to 900,
    )
    private val allFours = p(46f, 24f, 6f, arms = At(71f, 2.5f), legs = Ang(-90f, -180f), toe = 180f, head = 4f)
    val birdDog = loop(
        allFours to 900, allFours.copy(armR = Ang(6f), legL = Ang(-184f)) to 1000,
        allFours to 900, allFours.copy(armL = Ang(6f), legR = Ang(-184f)) to 1000,
    )
    val superman = loop(
        p(58f, 6f, 0f, arms = Ang(-2f, 0f), legs = Ang(180f), toe = 185f, head = 4f) to 900,
        p(58f, 6f, 13f, arms = Ang(18f, 20f), legs = Ang(167f, 165f), toe = 170f, head = 22f, curve = -1.5f) to 1100,
    )
    fun twist(held: Held) = loop(
        p(48f, 8f, 116f, arms = Ang(-44f, 14f), legs = At(80f, 9f), toe = 40f) to 750,
        p(48f, 8f, 112f, arms = Ang(-78f, -26f), legs = At(80f, 9f), toe = 40f) to 750, held = held,
    )

    // ---- Mobility and stretches ----
    val armCircles = loop(
        p(60f, 43f, arms = Ang(-90f)) to 420, p(60f, 43f, arms = Ang(0f)) to 420,
        p(60f, 43f, arms = Ang(90f)) to 420, p(60f, 43f, arms = Ang(180f)) to 420,
        p(60f, 43f, arms = Ang(270f)) to 0,
    )
    private fun bend(torso: Float) = p(
        60f, 43f, torso, arms = Ang(torso - 12f, torso + 18f), armL = Ang(torso + 12f, torso - 18f),
        legs = At(68f, 3f), legL = At(52f, 3f),
    )
    val sideBend = loop(bend(90f) to 1000, bend(68f) to 1200, bend(90f) to 1000, bend(112f) to 1200, front = true)
    val catCow = loop(
        allFours.copy(curve = 5f, head = -45f) to 1500, allFours.copy(curve = -3.5f, head = 38f) to 1500,
    )
    val forwardFold = loop(
        p(53f, 42f, -58f, arms = At(68f, 6f), legs = At(58f, 3f), head = -80f) to 1800,
        p(53f, 42f, -64f, arms = At(66f, 4f), legs = At(58f, 3f), head = -86f) to 1800,
    )
    val childPose = loop(
        p(40f, 15f, -8f, arms = Ang(-14f, 0f), legs = Ang(-32f, 180f), head = -16f, toe = 180f, curve = 2f) to 1800,
        p(38f, 14f, -8f, arms = Ang(-12f, 0f), legs = Ang(-30f, 180f), head = -18f, toe = 180f, curve = 2f) to 1800,
    )
    val cobra = loop(
        p(54f, 6f, 12f, arms = At(76f, 2.5f), legs = Ang(180f), toe = 182f, head = 20f) to 1500,
        p(54f, 6f, 46f, arms = At(76f, 2.5f), legs = Ang(180f), toe = 182f, head = 62f, curve = -2.5f) to 2000,
    )
    val quadStretch = loop(
        p(60f, 43f, arms = At(48f, 45f), armL = Ang(-40f, -10f), legs = At(48f, 42f), legL = At(60f, 3f), toe = 110f, toeL = 0f) to 1600,
        p(60f, 43f, arms = At(47f, 46f), armL = Ang(-36f, -6f), legs = At(47f, 43f), legL = At(60f, 3f), toe = 110f, toeL = 0f) to 1600,
    )
    val hipStretch = loop(
        p(54f, 23f, 90f, arms = At(68f, 26f), legs = At(76f, 3f), legL = Ang(-108f, 180f), toeL = 180f) to 1600,
        p(60f, 21f, 94f, arms = At(74f, 25f), legs = At(76f, 3f), legL = Ang(-122f, 180f), toeL = 180f) to 1800,
    )
    val chestOpener = loop(
        p(60f, 43f, arms = Ang(-40f, -20f)) to 1300, p(60f, 43f, 94f, arms = Ang(-142f, -146f)) to 1700,
    )

    // ---- More strength moves ----
    val goodMorning = loop(
        p(57f, 43f, legs = At(58f, 3f), arms = Ang(-40f, 110f)) to 1200,
        p(45f, 39f, 18f, legs = At(58f, 3f), arms = Ang(-112f, 38f), head = 28f) to 1200,
    )
    private val hipsR = Ang(-52f, -150f)
    private val hipsL = Ang(-128f, -30f)
    val sideLegRaise = loop(
        p(60f, 43f, arms = hipsR, armL = hipsL, legs = Ang(-88f), legL = At(56f, 3f)) to 900,
        p(59f, 43f, 93f, arms = hipsR, armL = hipsL, legs = Ang(-48f), legL = At(56f, 3f)) to 900, front = true,
    )
    val donkeyKick = loop(allFours to 900, allFours.copy(legR = Ang(-178f, -262f), toeR = -190f) to 900)
    private fun shift(right: Boolean) = p(
        if (right) 73f else 47f, 23f, if (right) 84f else 96f, arms = At(if (right) 75f else 49f, 40f), armL = At(if (right) 71f else 45f, 40f),
        legs = At(86f, 3f), legL = At(34f, 3f),
    )
    private val shiftMiddle = p(60f, 34f, arms = At(62f, 50f), armL = At(58f, 50f), legs = At(86f, 3f), legL = At(34f, 3f))
    val sideLunge = loop(shiftMiddle to 750, shift(true) to 850, shiftMiddle to 750, shift(false) to 850, front = true)
    private val highPlank = plankPose(20f, 6f, 20.5f, At(81f, 2.5f))
    val shoulderTap = loop(
        highPlank to 500, highPlank.copy(armR = At(85f, 24f)) to 500, highPlank to 500, highPlank.copy(armL = At(85f, 24f)) to 500,
    )
    val bearHold = loop(
        p(46f, 27f, 2f, arms = At(71f, 2.5f), legs = Ang(-72f, -164f), toe = -70f, head = 2f) to 1500,
        p(46f, 28f, 1f, arms = At(71f, 2.5f), legs = Ang(-72f, -163f), toe = -70f, head = 2f) to 1500,
    )
    val bridgeMarch = loop(
        bridgeUp to 700, bridgeUp.copy(legR = Ang(105f, 0f), toeR = 70f) to 800,
        bridgeUp to 700, bridgeUp.copy(legL = Ang(105f, 0f), toeL = 70f) to 800,
    )
    private fun drive(right: Boolean) = p(
        60f, 43f, 86f, arms = Ang(-40f, -12f), legs = if (right) At(74f, 31f) else floorR, legL = if (right) floorR else At(74f, 31f),
    )
    private val reachUp = p(60f, 43f, arms = Ang(78f, 86f))
    val kneeDrive = loop(reachUp to 500, drive(true) to 500, reachUp to 500, drive(false) to 500)
    val hollowHold = loop(
        p(62f, 6f, 164f, arms = Ang(158f), legs = Ang(18f), toe = 40f, head = 158f, curve = 1.5f) to 1400,
        p(62f, 6f, 162f, arms = Ang(156f), legs = Ang(20f), toe = 42f, head = 156f, curve = 1.5f) to 1400,
    )

    // ---- More mobility ----
    private fun hips(x: Float, y: Float) = p(x, y, 90f + (x - 60f), arms = hipsR, armL = hipsL, legs = At(70f, 3f), legL = At(50f, 3f))
    val hipCircles = loop(hips(66f, 40f) to 500, hips(60f, 38f) to 500, hips(54f, 40f) to 500, hips(60f, 41.5f) to 500, front = true)
    val legSwing = loop(
        p(60f, 43f, 92f, arms = Ang(-60f, -20f), armL = At(39f, 60f), legs = Ang(-42f, -38f), legL = floorR, toe = 40f, toeL = 0f) to 800,
        p(60f, 43f, 86f, arms = Ang(-60f, -20f), armL = At(39f, 60f), legs = Ang(-108f, -122f), legL = floorR, toe = -60f, toeL = 0f) to 800,
        prop = Wall(37f, true),
    )
    private fun openUp(arm: Limb, head: Float) = p(
        52f, 22f, 15f, arms = arm, armL = At(76f, 2.5f), legs = At(74f, 3f), legL = At(16f, 7f), toeL = -60f, head = head,
    )
    val lungeReach = loop(openUp(Ang(-80f), 10f) to 1400, openUp(Ang(88f), 40f) to 1600)
    val threadNeedle = loop(
        allFours.copy(armR = Ang(92f), head = 25f) to 1500, allFours.copy(armR = Ang(-112f, -160f), head = -30f) to 1500,
    )
    private val inchFold = p(17f, 42f, -58f, arms = At(34f, 5f), legs = At(22f, 3f), head = -80f)
    private val inchPlank = plankPose(22f, 6f, 20.5f, At(83f, 2.5f))
    val inchworm = loop(
        p(22f, 43f, legs = At(22f, 3f)) to 900, inchFold to 1200, inchPlank to 1200, inchFold to 900,
    )
    private fun low(x: Float) = p(x, 15f, 90f + (x - 60f) * 0.6f, arms = At(x + 2, 31f), armL = At(x - 2, 31f), legs = At(76f, 3f), legL = At(44f, 3f))
    val deepSquat = loop(low(63f) to 1500, low(57f) to 1500, front = true)
    val ankleRock = loop(
        p(48f, 23f, 88f, arms = At(66f, 27f), legs = At(68f, 3f), legL = Ang(-98f, 180f), toeL = 180f) to 1300,
        p(56f, 22f, 80f, arms = At(76f, 26f), legs = At(68f, 3f), legL = Ang(-116f, 180f), toeL = 180f) to 1300,
    )
    private val turnFeet = jackIn.copy(legR = At(69f, 3f), legL = At(51f, 3f))
    val standingTwist = loop(
        turnFeet.copy(armR = Ang(0f), armL = Ang(-180f)) to 700, turnFeet.copy(armR = At(78f, 66f), armL = At(73f, 63f)) to 900,
        turnFeet.copy(armR = Ang(0f), armL = Ang(-180f)) to 700, turnFeet.copy(armR = At(47f, 63f), armL = At(42f, 66f)) to 900, front = true,
    )
    val wallAngel = loop(
        wide(Ang(-8f, 88f), Ang(-172f, -268f)) to 1300, wide(Ang(58f, 88f), Ang(-238f, -268f)) to 1300, front = true,
    )
    private fun dog(right: Boolean): Pose {
        val bent = At(39f, 11f)
        val flat = At(34f, 4f)
        return p(
            50f, 40f, -35f, arms = At(82f, 2.5f), legs = if (right) bent else flat, legL = if (right) flat else bent,
            toe = if (right) -65f else -15f, toeL = if (right) -15f else -65f, head = -45f,
        )
    }
    val dogWalk = loop(dog(true) to 900, dog(false) to 900)

    // ---- More stretches ----
    val seatedFold = loop(
        p(38f, 8f, 68f, arms = At(66f, 16f), legs = Ang(-3f), toe = 85f) to 1800,
        p(38f, 8f, 38f, arms = At(74f, 11f), legs = Ang(-3f), toe = 85f, head = 20f, curve = 3f) to 2200,
    )
    val butterfly = loop(
        p(60f, 8f, arms = At(62f, 9f), armL = At(58f, 9f), legs = At(65.5f, 4f), legL = At(54.5f, 4f)) to 1200,
        p(60f, 8f, arms = At(62f, 9f), armL = At(58f, 9f), legs = At(64f, 3.5f), legL = At(56f, 3.5f)) to 1200, front = true,
    )
    val figureFour = loop(
        lieBent.copy(armR = Ang(30f, 8f), armL = Ang(30f, 8f), legL = At(88f, 3f), legR = At(80f, 21f)) to 1600,
        lieBent.copy(armR = Ang(36f, 14f), armL = Ang(36f, 14f), legL = At(82f, 26f), legR = At(72f, 25f), toeL = 60f) to 2000,
    )
    val kneeToChest = loop(
        p(60f, 6f, 180f, arms = At(50f, 20f), legs = Ang(112f, 0f), legL = Ang(0f), toe = 60f, toeL = 85f) to 1600,
        p(60f, 6f, 180f, arms = At(46f, 22f), legs = Ang(128f, 14f), legL = Ang(0f), toe = 70f, toeL = 85f) to 1800,
    )
    val lyingHamstring = loop(
        p(60f, 6f, 180f, arms = At(56f, 20f), legs = Ang(72f, 58f), legL = Ang(0f), toe = 130f, toeL = 85f) to 1700,
        p(60f, 6f, 180f, arms = At(55f, 20f), legs = Ang(90f, 86f), legL = Ang(0f), toe = 165f, toeL = 85f) to 1900,
    )
    val calfStretch = loop(
        p(57f, 39f, 76f, arms = At(88f, 60f), legs = At(72f, 3f), legL = At(44f, 3f)) to 1700,
        p(60f, 38f, 74f, arms = At(88f, 60f), legs = At(72f, 3f), legL = At(44f, 3f)) to 1700, prop = Wall(91f, false),
    )
    val tricepsStretch = loop(
        wide(Ang(74f, 238f), Ang(94f, 22f)) to 1600, wide(Ang(84f, 246f), Ang(98f, 28f)) to 1800, front = true,
    )
    val crossBody = loop(
        wide(Ang(178f, 180f), Ang(-105f, 58f)) to 1600, wide(Ang(172f, 176f), Ang(-100f, 66f)) to 1800, front = true,
    )
    val neckTilt = loop(
        jackIn to 900, jackIn.copy(head = 58f) to 1600, jackIn to 900, jackIn.copy(head = 122f) to 1600, front = true,
    )
    val pigeon = loop(
        p(52f, 9f, 60f, arms = At(74f, 9f), legs = Ang(2f, -170f), legL = Ang(186f), toe = 180f, toeL = 184f) to 1700,
        p(52f, 9f, 28f, arms = At(88f, 3f), legs = Ang(2f, -170f), legL = Ang(186f), toe = 180f, toeL = 184f, head = 12f) to 2200,
    )
}
