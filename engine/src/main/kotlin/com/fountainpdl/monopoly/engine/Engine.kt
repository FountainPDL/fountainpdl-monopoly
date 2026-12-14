package com.fountainpdl.monopoly.engine

import kotlin.random.Random

/**
 * Turn engine. Pure: (state, action) -> new state. An illegal action returns the
 * same state instance. Implemented so far: rolling, moving, doubles, jail, GO salary,
 * buying, rent, taxes, cards, bankruptcy, winner.
 * Not yet: auctions (declining just skips), building, mortgages, trades.
 */
object Engine {
    fun apply(state: GameState, action: Action): GameState {
        if (state.phase == Phase.GAME_OVER) return state
        val w = Work(state)
        val ok = when (action) {
            Action.RollDice -> w.roll()
            Action.BuyProperty -> w.buy()
            Action.DeclineProperty -> w.decline()
            Action.EndTurn -> w.endTurn()
            Action.PayJailFine -> w.payJailFine()
            Action.UseJailCard -> w.useJailCard()
            else -> false
        }
        return if (ok) w.build() else state
    }
}

private class Work(private val base: GameState) {
    private val config = base.config
    private val players = base.players.toMutableList()
    private val props = base.properties.toMutableMap()
    private val chance = ArrayDeque(base.chanceDeck)
    private val community = ArrayDeque(base.communityDeck)
    private var current = base.currentPlayerId
    private var phase = base.phase
    private var doubles = base.doublesCount
    private var rollAgain = base.rollAgain
    private var pot = base.freeParkingPot
    private var turn = base.turnNumber
    private var lastRoll = base.lastRoll
    private var rollCounter = base.rollCounter
    private var winner = base.winnerId
    private val log = base.log.toMutableList()
    private var moveWho = base.moveWho
    private var moveFrom = base.moveFrom
    private var moveSteps = base.moveSteps
    private val cardIds = base.cardIds.toMutableList()

    fun build(): GameState = base.copy(
        players = players.toList(),
        properties = props.toMap(),
        chanceDeck = chance.toList(),
        communityDeck = community.toList(),
        currentPlayerId = current,
        phase = phase,
        doublesCount = doubles,
        freeParkingPot = pot,
        turnNumber = turn,
        lastRoll = lastRoll,
        rollCounter = rollCounter,
        rollAgain = rollAgain,
        winnerId = winner,
        log = log.toList(),
        moveWho = moveWho,
        moveFrom = moveFrom,
        moveSteps = moveSteps,
        cardIds = cardIds.toList(),
    )

    // ---- helpers ----
    private fun me(): Player = players[current]
    private fun setP(id: Int, f: (Player) -> Player) { players[id] = f(players[id]) }
    private fun money(a: Int): String = config.currency.format(a)
    private fun say(s: String) {
        log.add(s)
        if (log.size > 80) log.removeAt(0)
    }
    private fun gain(id: Int, a: Int) { setP(id) { it.copy(cash = it.cash + a) } }

    // ---- actions ----
    fun roll(): Boolean {
        if (phase != Phase.AWAIT_ROLL) return false
        val p = me()
        rollCounter++
        val rng = Random(config.seed * 1_000_003L + rollCounter)
        val r = DiceRoll(rng.nextInt(1, 7), rng.nextInt(1, 7))
        lastRoll = r
        rollAgain = false
        moveWho = current
        moveFrom = p.position
        moveSteps = 0
        cardIds.clear()
        say("${p.name} rolled ${r.a} + ${r.b}")

        if (p.inJail) {
            doubles = 0
            if (r.isDouble) {
                say("${p.name} rolled doubles and leaves jail")
                leaveJail()
                moveBy(r.total)
            } else {
                val turns = p.jailTurns + 1
                if (turns >= 3) {
                    say("${p.name} pays the ${money(config.jailFine)} fine after three turns")
                    pay(current, null, config.jailFine)
                    if (!me().bankrupt) {
                        leaveJail()
                        moveBy(r.total)
                    }
                } else {
                    setP(current) { it.copy(jailTurns = turns) }
                    say("${p.name} stays in jail")
                }
            }
            settle()
            return true
        }

        if (r.isDouble) {
            doubles++
            if (doubles >= 3) {
                say("${p.name} rolled three doubles and goes to jail")
                sendToJail(current)
                settle()
                return true
            }
            rollAgain = true
        } else {
            doubles = 0
        }
        moveBy(r.total)
        settle()
        return true
    }

    fun buy(): Boolean {
        if (phase != Phase.AWAIT_BUY_DECISION) return false
        val p = me()
        val sp = Board.spaces[p.position]
        val price = sp.purchasePrice() ?: return false
        if (p.cash < price) return false
        setP(current) { it.copy(cash = it.cash - price) }
        props[sp.index] = PropertyState(ownerId = current)
        say("${p.name} bought ${sp.name} for ${money(price)}")
        phase = Phase.AWAIT_END_TURN
        settle()
        return true
    }

    fun decline(): Boolean {
        if (phase != Phase.AWAIT_BUY_DECISION) return false
        say("${me().name} skipped ${Board.spaces[me().position].name}")
        phase = Phase.AWAIT_END_TURN
        settle()
        return true
    }

    fun endTurn(): Boolean {
        if (phase != Phase.AWAIT_END_TURN) return false
        doubles = 0
        rollAgain = false
        var next = (current + 1) % players.size
        while (players[next].bankrupt) next = (next + 1) % players.size
        current = next
        phase = Phase.AWAIT_ROLL
        turn++
        return true
    }

    fun payJailFine(): Boolean {
        val p = me()
        if (phase != Phase.AWAIT_ROLL || !p.inJail || p.cash < config.jailFine) return false
        pay(current, null, config.jailFine)
        leaveJail()
        say("${p.name} paid ${money(config.jailFine)} to leave jail")
        return true
    }

    fun useJailCard(): Boolean {
        val p = me()
        if (phase != Phase.AWAIT_ROLL || !p.inJail || p.jailCards <= 0) return false
        setP(current) { it.copy(jailCards = it.jailCards - 1) }
        leaveJail()
        if (!chance.contains(9)) chance.addLast(9)
        else if (!community.contains(105)) community.addLast(105)
        say("${p.name} used a Get Out of Jail Free card")
        return true
    }

    // ---- movement and landing ----
    private fun settle() {
        if (phase == Phase.AWAIT_BUY_DECISION || phase == Phase.GAME_OVER) return
        val p = me()
        if (rollAgain && !p.inJail && !p.bankrupt) {
            phase = Phase.AWAIT_ROLL
            rollAgain = false
        } else {
            phase = Phase.AWAIT_END_TURN
        }
    }

    private fun passGo() {
        gain(current, config.goSalary)
        say("${me().name} collected ${money(config.goSalary)} for passing GO")
    }

    private fun moveBy(steps: Int) {
        val pos = me().position
        moveSteps = steps
        if (pos + steps >= Board.SIZE) passGo()
        setP(current) { it.copy(position = (pos + steps) % Board.SIZE) }
        land(steps)
    }

    private fun moveTo(index: Int) {
        if (index < me().position) passGo()
        setP(current) { it.copy(position = index) }
    }

    private fun sendToJail(id: Int) {
        setP(id) { it.copy(position = Board.JAIL_INDEX, inJail = true, jailTurns = 0) }
        doubles = 0
        rollAgain = false
        say("${players[id].name} goes to jail")
    }

    private fun leaveJail() {
        setP(current) { it.copy(inJail = false, jailTurns = 0) }
    }

    private fun land(total: Int, railDouble: Boolean = false, utilTen: Boolean = false) {
        val p = me()
        val sp = Board.spaces[p.position]
        say("${p.name} landed on ${sp.name}")
        when (sp) {
            is Corner -> when (sp.kind) {
                CornerKind.GO -> if (config.doubleGoOnLanding) gain(current, config.goSalary)
                CornerKind.JAIL -> {}
                CornerKind.FREE_PARKING -> if (config.freeParkingJackpot && pot > 0) {
                    say("${p.name} collects ${money(pot)} from Free Parking")
                    gain(current, pot)
                    pot = 0
                }
                CornerKind.GO_TO_JAIL -> sendToJail(current)
            }
            is Tax -> {
                say("${p.name} pays ${money(sp.amount)} tax")
                pay(current, null, sp.amount)
            }
            is CardSpace -> draw(sp.deck, total)
            else -> property(sp, total, railDouble, utilTen)
        }
    }

    private fun property(sp: Space, total: Int, railDouble: Boolean, utilTen: Boolean) {
        val st = props.getValue(sp.index)
        val owner = st.ownerId
        if (owner == null) {
            val price = sp.purchasePrice() ?: return
            if (me().cash >= price) {
                phase = Phase.AWAIT_BUY_DECISION
                say("${me().name} can buy ${sp.name} for ${money(price)}")
            } else {
                say("${me().name} cannot afford ${sp.name}")
            }
            return
        }
        if (owner == current || st.mortgaged || players[owner].bankrupt) return
        val rent = rentFor(sp, owner, total, railDouble, utilTen)
        say("${me().name} pays ${money(rent)} rent to ${players[owner].name}")
        pay(current, owner, rent)
    }

    private fun rentFor(sp: Space, owner: Int, total: Int, railDouble: Boolean, utilTen: Boolean): Int =
        when (sp) {
            is Street -> {
                val houses = props.getValue(sp.index).houses
                val fullSet = Board.streetsIn(sp.group).all { props.getValue(it.index).ownerId == owner }
                if (houses == 0) {
                    if (fullSet) sp.rents[0] * 2 else sp.rents[0]
                } else {
                    sp.rents[houses]
                }
            }
            is Railroad -> {
                val n = Board.spaces.filterIsInstance<Railroad>().count { props.getValue(it.index).ownerId == owner }
                Board.RAILROAD_RENT[n - 1] * (if (railDouble) 2 else 1)
            }
            is Utility -> {
                val n = Board.spaces.filterIsInstance<Utility>().count { props.getValue(it.index).ownerId == owner }
                val mult = if (utilTen) 10 else Board.UTILITY_MULTIPLIER[n - 1]
                mult * total * Economy.UNIT
            }
            else -> 0
        }

    // ---- money ----
    private fun pay(payerId: Int, creditor: Int?, amount: Int) {
        if (amount <= 0) return
        val payer = players[payerId]
        if (payer.cash >= amount) {
            setP(payerId) { it.copy(cash = it.cash - amount) }
            if (creditor != null) {
                gain(creditor, amount)
            } else if (config.freeParkingJackpot) {
                pot += amount
            }
            return
        }
        say("${payer.name} cannot pay ${money(amount)} and is bankrupt")
        declareBankrupt(payerId, creditor, payer.cash)
    }

    private fun declareBankrupt(id: Int, creditor: Int?, cashHeld: Int) {
        val p = players[id]
        for ((idx, st) in props.entries.toList()) {
            if (st.ownerId == id) {
                props[idx] = if (creditor != null) PropertyState(ownerId = creditor) else PropertyState()
            }
        }
        if (creditor != null) {
            setP(creditor) { it.copy(cash = it.cash + cashHeld, jailCards = it.jailCards + p.jailCards) }
        }
        setP(id) { it.copy(cash = 0, bankrupt = true, jailCards = 0, inJail = false) }
        val alive = players.filter { !it.bankrupt }
        if (alive.size == 1) {
            winner = alive[0].id
            phase = Phase.GAME_OVER
            say("${alive[0].name} wins the game!")
        }
    }

    // ---- cards ----
    private fun draw(deck: DeckType, total: Int) {
        val q = if (deck == DeckType.CHANCE) chance else community
        val id = q.removeFirst()
        val card = Cards.byId.getValue(id)
        cardIds.add(id)
        if (card.effect != CardEffect.GetOutOfJailFree) q.addLast(id)
        say("${me().name} drew: ${card.describe(config.currency)}")
        applyEffect(card.effect, total)
    }

    private fun nearest(options: List<Int>): Int {
        val pos = me().position
        return options.firstOrNull { it > pos } ?: options.first()
    }

    private fun applyEffect(effect: CardEffect, total: Int) {
        when (val e = effect) {
            is CardEffect.Collect -> gain(current, e.amount)
            is CardEffect.Pay -> pay(current, null, e.amount)
            is CardEffect.MoveTo -> {
                moveTo(e.index)
                land(total)
            }
            is CardEffect.MoveBack -> {
                setP(current) { it.copy(position = (it.position - e.spaces + Board.SIZE) % Board.SIZE) }
                land(total)
            }
            CardEffect.NearestRailroad -> {
                moveTo(nearest(listOf(5, 15, 25, 35)))
                land(total, railDouble = true)
            }
            CardEffect.NearestUtility -> {
                moveTo(nearest(listOf(12, 28)))
                land(total, utilTen = true)
            }
            CardEffect.GoToJail -> sendToJail(current)
            CardEffect.GetOutOfJailFree -> setP(current) { it.copy(jailCards = it.jailCards + 1) }
            is CardEffect.PayEachPlayer -> {
                for (o in players.toList()) {
                    if (o.id != current && !o.bankrupt && !me().bankrupt) pay(current, o.id, e.amount)
                }
            }
            is CardEffect.CollectFromEachPlayer -> {
                for (o in players.toList()) {
                    if (o.id != current && !o.bankrupt) pay(o.id, current, e.amount)
                }
            }
            is CardEffect.Repairs -> {
                var houses = 0
                var hotels = 0
                for (st in props.values) {
                    if (st.ownerId == current) {
                        if (st.houses == 5) hotels++ else houses += st.houses
                    }
                }
                pay(current, null, houses * e.perHouse + hotels * e.perHotel)
            }
        }
    }
}
