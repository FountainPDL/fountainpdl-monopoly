package com.fountainpdl.monopoly.engine

import kotlin.random.Random

/**
 * Turn engine. Pure: (state, action) -> new state. An illegal action returns the
 * same state instance, so `isLegal` can test any action without side effects.
 * Covers: rolling, moving, doubles, jail, GO, buying, auctions, rent, taxes, cards,
 * houses and hotels, mortgages, trades, debts and bankruptcy.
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
            Action.PayDebt -> w.payDebt()
            Action.AcceptTrade -> w.acceptTrade()
            Action.RejectTrade -> w.rejectTrade()
            is Action.Bid -> w.bid(action.playerId, action.amount)
            is Action.PassAuction -> w.passAuction(action.playerId)
            is Action.Build -> w.buildHouse(action.spaceIndex)
            is Action.SellBuilding -> w.sellBuilding(action.spaceIndex)
            is Action.Mortgage -> w.mortgage(action.spaceIndex)
            is Action.Unmortgage -> w.unmortgage(action.spaceIndex)
            is Action.ProposeTrade -> w.proposeTrade(action.offer)
            is Action.DeclareBankruptcy -> w.bankruptcyAction(action.playerId)
        }
        return if (ok) w.build() else state
    }

    /** True when the action would change the game. Does not modify anything. */
    fun isLegal(state: GameState, action: Action): Boolean = apply(state, action) !== state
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
    private var housesLeft = base.housesLeft
    private var hotelsLeft = base.hotelsLeft
    private var auction = base.auction
    private val debts = base.debts.toMutableList()
    private var trade = base.trade
    private var phaseBeforeTrade = base.phaseBeforeTrade
    private val pendingAuctions = base.pendingAuctions.toMutableList()
    private var tradeTried = base.tradeTried

    fun build(): GameState = base.copy(
        players = players.toList(),
        properties = props.toMap(),
        chanceDeck = chance.toList(),
        communityDeck = community.toList(),
        currentPlayerId = current,
        phase = phase,
        doublesCount = doubles,
        housesLeft = housesLeft,
        hotelsLeft = hotelsLeft,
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
        auction = auction,
        debts = debts.toList(),
        trade = trade,
        phaseBeforeTrade = phaseBeforeTrade,
        pendingAuctions = pendingAuctions.toList(),
        tradeTried = tradeTried,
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

    /** Whoever must act: the debtor while a debt is open, otherwise the current player. */
    private fun actor(): Int = if (phase == Phase.DEBT && debts.isNotEmpty()) debts[0].debtorId else current

    // ---- turn actions ----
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
                        if (debts.isEmpty()) moveBy(r.total)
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
        val sp = Board.spaces[me().position]
        say("${me().name} did not buy ${sp.name}")
        if (config.auctionsEnabled) {
            startAuction(sp.index)
        } else {
            phase = Phase.AWAIT_END_TURN
            settle()
        }
        return true
    }

    fun endTurn(): Boolean {
        if (phase != Phase.AWAIT_END_TURN) return false
        doubles = 0
        rollAgain = false
        tradeTried = false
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

    // ---- auctions ----
    private fun startAuction(idx: Int) {
        val order = ArrayList<Int>()
        var i = (current + 1) % players.size
        repeat(players.size) {
            if (!players[i].bankrupt) order.add(i)
            i = (i + 1) % players.size
        }
        auction = AuctionState(idx, 0, null, order, order[0])
        phase = Phase.AUCTION
        say("Auction for ${Board.spaces[idx].name} begins")
    }

    fun bid(pid: Int, amount: Int): Boolean {
        val a = auction ?: return false
        if (phase != Phase.AUCTION || pid != a.toAct) return false
        val minNext = if (a.currentBid == 0) Economy.AUCTION_STEP else a.currentBid + Economy.AUCTION_STEP
        if (amount < minNext || amount > players[pid].cash) return false
        val idx = a.active.indexOf(pid)
        val next = a.active[(idx + 1) % a.active.size]
        auction = a.copy(currentBid = amount, highBidderId = pid, toAct = next)
        say("${players[pid].name} bids ${money(amount)}")
        finishAuctionIfDone()
        return true
    }

    fun passAuction(pid: Int): Boolean {
        val a = auction ?: return false
        if (phase != Phase.AUCTION || pid != a.toAct) return false
        val idx = a.active.indexOf(pid)
        val remaining = a.active.filter { it != pid }
        say("${players[pid].name} passes")
        auction = if (remaining.isEmpty()) {
            a.copy(active = remaining)
        } else {
            a.copy(active = remaining, toAct = remaining[idx % remaining.size])
        }
        finishAuctionIfDone()
        return true
    }

    private fun finishAuctionIfDone() {
        val a = auction ?: return
        val high = a.highBidderId
        if (a.active.isEmpty()) {
            say("Nobody bid. ${Board.spaces[a.spaceIndex].name} stays with the bank")
            auction = null
            phase = Phase.AWAIT_END_TURN
            settle()
        } else if (high != null && a.active.size == 1 && a.active[0] == high) {
            setP(high) { it.copy(cash = it.cash - a.currentBid) }
            props[a.spaceIndex] = PropertyState(ownerId = high)
            say("${players[high].name} wins ${Board.spaces[a.spaceIndex].name} for ${money(a.currentBid)}")
            auction = null
            phase = Phase.AWAIT_END_TURN
            settle()
        }
    }

    // ---- houses, hotels, mortgages ----
    private fun streetOf(idx: Int): Street? = Board.spaces.getOrNull(idx) as? Street

    private fun canManage(): Boolean = phase == Phase.AWAIT_ROLL || phase == Phase.AWAIT_END_TURN
    private fun canRaiseCash(): Boolean =
        canManage() || phase == Phase.AWAIT_BUY_DECISION || phase == Phase.DEBT

    fun buildHouse(idx: Int): Boolean {
        if (!canManage()) return false
        val a = current
        val sp = streetOf(idx) ?: return false
        val st = props[idx] ?: return false
        if (st.ownerId != a) return false
        val group = Board.streetsIn(sp.group)
        if (group.any { props.getValue(it.index).ownerId != a || props.getValue(it.index).mortgaged }) return false
        val h = st.houses
        if (h >= 5) return false
        if (group.any { props.getValue(it.index).houses < h }) return false
        val cost = sp.houseCost
        if (players[a].cash < cost) return false
        if (h < 4) {
            if (housesLeft <= 0) return false
            housesLeft--
        } else {
            if (hotelsLeft <= 0) return false
            hotelsLeft--
            housesLeft += 4
        }
        setP(a) { it.copy(cash = it.cash - cost) }
        props[idx] = st.copy(houses = h + 1)
        say("${players[a].name} built ${if (h + 1 == 5) "a hotel" else "a house"} on ${sp.name}")
        return true
    }

    fun sellBuilding(idx: Int): Boolean {
        if (!canRaiseCash()) return false
        val a = actor()
        val sp = streetOf(idx) ?: return false
        val st = props[idx] ?: return false
        if (st.ownerId != a || st.houses <= 0) return false
        val group = Board.streetsIn(sp.group)
        if (group.any { props.getValue(it.index).houses > st.houses }) return false
        if (st.houses == 5) {
            if (housesLeft < 4) return false
            housesLeft -= 4
            hotelsLeft++
        } else {
            housesLeft++
        }
        gain(a, sp.houseCost / 2)
        props[idx] = st.copy(houses = st.houses - 1)
        say("${players[a].name} sold a building on ${sp.name} for ${money(sp.houseCost / 2)}")
        return true
    }

    fun mortgage(idx: Int): Boolean {
        if (!canRaiseCash()) return false
        val a = actor()
        val st = props[idx] ?: return false
        if (st.ownerId != a || st.mortgaged) return false
        val sp = Board.spaces[idx]
        if (sp is Street && Board.streetsIn(sp.group).any { props.getValue(it.index).houses > 0 }) return false
        val value = Rules.mortgageValue(idx)
        gain(a, value)
        props[idx] = st.copy(mortgaged = true)
        say("${players[a].name} mortgaged ${sp.name} for ${money(value)}")
        return true
    }

    fun unmortgage(idx: Int): Boolean {
        if (!canManage()) return false
        val a = current
        val st = props[idx] ?: return false
        if (st.ownerId != a || !st.mortgaged) return false
        val cost = Rules.unmortgageCost(idx)
        if (players[a].cash < cost) return false
        setP(a) { it.copy(cash = it.cash - cost) }
        props[idx] = st.copy(mortgaged = false)
        say("${players[a].name} paid ${money(cost)} to lift the mortgage on ${Board.spaces[idx].name}")
        return true
    }

    // ---- trades ----
    private fun tradable(idx: Int, owner: Int): Boolean {
        val st = props[idx] ?: return false
        if (st.ownerId != owner) return false
        val sp = Board.spaces[idx]
        if (sp is Street && Board.streetsIn(sp.group).any { (props[it.index]?.houses ?: 0) > 0 }) return false
        return true
    }

    private fun tradeValid(o: TradeOffer): Boolean {
        if (o.fromId == o.toId) return false
        if (o.fromId !in players.indices || o.toId !in players.indices) return false
        val a = players[o.fromId]
        val b = players[o.toId]
        if (a.bankrupt || b.bankrupt) return false
        if (o.giveCash < 0 || o.takeCash < 0 || o.giveJailCards < 0 || o.takeJailCards < 0) return false
        if (a.cash < o.giveCash || b.cash < o.takeCash) return false
        if (a.jailCards < o.giveJailCards || b.jailCards < o.takeJailCards) return false
        if (o.giveProperties.distinct().size != o.giveProperties.size) return false
        if (o.takeProperties.distinct().size != o.takeProperties.size) return false
        for (i in o.giveProperties) if (!tradable(i, o.fromId)) return false
        for (i in o.takeProperties) if (!tradable(i, o.toId)) return false
        val empty = o.giveCash == 0 && o.takeCash == 0 && o.giveJailCards == 0 && o.takeJailCards == 0 &&
            o.giveProperties.isEmpty() && o.takeProperties.isEmpty()
        return !empty
    }

    fun proposeTrade(o: TradeOffer): Boolean {
        if (!canManage() || o.fromId != current || !tradeValid(o)) return false
        trade = o
        tradeTried = true
        phaseBeforeTrade = phase
        phase = Phase.TRADE
        say("${players[o.fromId].name} proposes a trade to ${players[o.toId].name}")
        return true
    }

    fun acceptTrade(): Boolean {
        val o = trade ?: return false
        if (phase != Phase.TRADE || !tradeValid(o)) return false
        // A mortgaged property changes hands with 10% interest owed to the bank by its new owner.
        val interestTo = o.giveProperties.filter { props.getValue(it).mortgaged }.sumOf { Rules.mortgageValue(it) / 10 }
        val interestFrom = o.takeProperties.filter { props.getValue(it).mortgaged }.sumOf { Rules.mortgageValue(it) / 10 }
        val fromCash = players[o.fromId].cash - o.giveCash + o.takeCash - interestFrom
        val toCash = players[o.toId].cash + o.giveCash - o.takeCash - interestTo
        if (fromCash < 0 || toCash < 0) return false
        setP(o.fromId) { it.copy(cash = fromCash, jailCards = it.jailCards - o.giveJailCards + o.takeJailCards) }
        setP(o.toId) { it.copy(cash = toCash, jailCards = it.jailCards + o.giveJailCards - o.takeJailCards) }
        for (i in o.giveProperties) props[i] = props.getValue(i).copy(ownerId = o.toId)
        for (i in o.takeProperties) props[i] = props.getValue(i).copy(ownerId = o.fromId)
        say("${players[o.toId].name} accepted the trade with ${players[o.fromId].name}")
        trade = null
        phase = phaseBeforeTrade
        return true
    }

    fun rejectTrade(): Boolean {
        val o = trade ?: return false
        if (phase != Phase.TRADE) return false
        say("${players[o.toId].name} declined the trade")
        trade = null
        phase = phaseBeforeTrade
        return true
    }

    // ---- debts and bankruptcy ----
    private fun buildingSaleValue(id: Int): Int {
        var t = 0
        for ((idx, st) in props) {
            if (st.ownerId == id && st.houses > 0) {
                val sp = streetOf(idx) ?: continue
                t += st.houses * sp.houseCost / 2
            }
        }
        return t
    }

    private fun liquidationValue(id: Int): Int {
        var t = buildingSaleValue(id)
        for ((idx, st) in props) {
            if (st.ownerId == id && !st.mortgaged) t += Rules.mortgageValue(idx)
        }
        return t
    }

    fun payDebt(): Boolean {
        if (phase != Phase.DEBT || debts.isEmpty()) return false
        val d = debts[0]
        if (players[d.debtorId].cash < d.amount) return false
        setP(d.debtorId) { it.copy(cash = it.cash - d.amount) }
        val cr = d.creditorId
        if (cr != null) gain(cr, d.amount) else if (config.freeParkingJackpot) pot += d.amount
        debts.removeAt(0)
        say("${players[d.debtorId].name} paid ${money(d.amount)}")
        if (debts.isEmpty()) {
            phase = Phase.AWAIT_END_TURN
            settle()
        }
        return true
    }

    fun bankruptcyAction(pid: Int): Boolean {
        if (phase != Phase.DEBT || debts.isEmpty() || debts[0].debtorId != pid) return false
        val cr = debts[0].creditorId
        say("${players[pid].name} declares bankruptcy")
        declareBankrupt(pid, cr)
        if (phase != Phase.GAME_OVER && debts.isEmpty()) {
            phase = Phase.AWAIT_END_TURN
            settle()
        }
        return true
    }

    private fun declareBankrupt(id: Int, creditor: Int?) {
        val p = players[id]
        val cashHeld = p.cash + buildingSaleValue(id)
        val released = ArrayList<Int>()
        for ((idx, st) in props.entries.toList()) {
            if (st.ownerId == id) {
                if (creditor == null) released.add(idx)
                if (st.houses == 5) hotelsLeft++ else housesLeft += st.houses
                props[idx] = if (creditor != null) {
                    PropertyState(ownerId = creditor, mortgaged = st.mortgaged)
                } else {
                    PropertyState()
                }
            }
        }
        pendingAuctions.addAll(released.sorted())
        if (creditor != null) {
            setP(creditor) { it.copy(cash = it.cash + cashHeld, jailCards = it.jailCards + p.jailCards) }
        }
        setP(id) { it.copy(cash = 0, bankrupt = true, jailCards = 0, inJail = false) }
        debts.removeAll { it.debtorId == id }
        for (i in debts.indices) {
            if (debts[i].creditorId == id) debts[i] = debts[i].copy(creditorId = null)
        }
        val alive = players.filter { !it.bankrupt }
        if (alive.size == 1) {
            winner = alive[0].id
            phase = Phase.GAME_OVER
            say("${alive[0].name} wins the game!")
        }
    }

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
        if (payer.cash + liquidationValue(payerId) >= amount) {
            debts.add(Debt(payerId, creditor, amount))
            phase = Phase.DEBT
            say("${payer.name} owes ${money(amount)} and must raise cash")
            return
        }
        say("${payer.name} cannot pay ${money(amount)} and is bankrupt")
        declareBankrupt(payerId, creditor)
    }

    // ---- movement and landing ----
    private fun settle() {
        if (phase == Phase.AWAIT_BUY_DECISION || phase == Phase.AUCTION || phase == Phase.DEBT ||
            phase == Phase.TRADE || phase == Phase.GAME_OVER
        ) return
        if (pendingAuctions.isNotEmpty()) {
            startAuction(pendingAuctions.removeAt(0))
            return
        }
        val p = me()
        if (p.bankrupt) {
            // a player who just went out does not get to finish their turn
            phase = Phase.AWAIT_END_TURN
            endTurn()
            return
        }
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
            } else if (config.auctionsEnabled) {
                say("${me().name} cannot afford ${sp.name}")
                startAuction(sp.index)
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
