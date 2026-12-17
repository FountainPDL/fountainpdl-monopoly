package com.fountainpdl.monopoly.engine

/**
 * Heuristic computer player. Always returns a legal action (or null if none).
 * Handles rolling, buying, bidding in auctions, building, lifting mortgages,
 * raising cash when in debt, and answering trade offers.
 */
object Ai {
    fun isAi(k: PlayerKind): Boolean =
        k == PlayerKind.AI_EASY || k == PlayerKind.AI_NORMAL || k == PlayerKind.AI_HARD

    private fun reserve(k: PlayerKind): Int = when (k) {
        PlayerKind.AI_EASY -> 0
        PlayerKind.AI_HARD -> 250_000
        else -> 150_000
    }

    private val buildOrder = listOf(
        ColorGroup.ORANGE, ColorGroup.RED, ColorGroup.YELLOW, ColorGroup.PINK,
        ColorGroup.LIGHT_BLUE, ColorGroup.GREEN, ColorGroup.DARK_BLUE, ColorGroup.BROWN,
    )

    private fun legal(s: GameState, a: Action): Boolean = Engine.isLegal(s, a)

    fun choose(s: GameState): Action? {
        if (s.phase == Phase.GAME_OVER) return null
        val p = s.players[s.actingId]
        return when (s.phase) {
            Phase.AWAIT_ROLL -> when {
                p.inJail && p.jailCards > 0 -> Action.UseJailCard
                p.inJail && p.cash >= s.config.jailFine + reserve(p.kind) + 200_000 -> Action.PayJailFine
                else -> Action.RollDice
            }
            Phase.AWAIT_BUY_DECISION -> {
                val price = Board.spaces[p.position].purchasePrice() ?: 0
                if (p.cash - price >= reserve(p.kind)) Action.BuyProperty else Action.DeclineProperty
            }
            Phase.AWAIT_END_TURN -> endTurn(s, p)
            Phase.AUCTION -> auction(s, p)
            Phase.DEBT -> debt(s, p)
            Phase.TRADE -> trade(s, p)
            else -> null
        }
    }

    // ---- end of turn: build and lift mortgages while there is spare cash ----
    private fun endTurn(s: GameState, p: Player): Action {
        val res = reserve(p.kind)
        for (g in buildOrder) {
            for (st in Board.streetsIn(g)) {
                val a = Action.Build(st.index)
                if (p.cash - st.houseCost >= res && legal(s, a)) return a
            }
        }
        for ((idx, ps) in s.properties) {
            if (ps.ownerId == p.id && ps.mortgaged && p.cash - Rules.unmortgageCost(idx) >= res + 200_000) {
                val a = Action.Unmortgage(idx)
                if (legal(s, a)) return a
            }
        }
        proposeTrade(s, p)?.let { return it }
        return Action.EndTurn
    }

    /** Normal and hard computers sometimes offer cash for the last street they need to complete a set. */
    private fun proposeTrade(s: GameState, p: Player): Action? {
        if (p.kind == PlayerKind.AI_EASY || s.tradeTried) return null
        if ((s.turnNumber / s.players.size) % 3 != 2) return null
        val res = reserve(p.kind)
        for (g in buildOrder) {
            val streets = Board.streetsIn(g)
            val mine = streets.filter { Rules.owner(s, it.index) == p.id }
            val missing = streets.filter { Rules.owner(s, it.index) != p.id }
            if (mine.isEmpty() || missing.size != 1) continue
            val target = missing[0]
            val q = Rules.owner(s, target.index) ?: continue
            if (s.players[q].bankrupt) continue
            val offerCash = ((target.price * 2) / 10_000) * 10_000
            if (p.cash - offerCash < res) continue
            val a = Action.ProposeTrade(TradeOffer(fromId = p.id, toId = q, giveCash = offerCash, takeProperties = listOf(target.index)))
            if (legal(s, a)) return a
        }
        return null
    }

    // ---- auctions ----
    private fun valueFactor(s: GameState, pid: Int, idx: Int): Double {
        val sp = Board.spaces[idx]
        if (sp is Street) {
            val owners = Board.streetsIn(sp.group).filter { it.index != idx }.map { Rules.owner(s, it.index) }
            if (owners.all { it == pid }) return 1.6
            val first = owners.firstOrNull()
            if (first != null && first != pid && owners.all { it == first }) return 1.25
            return 0.95
        }
        if (sp is Railroad) {
            val n = Board.spaces.filterIsInstance<Railroad>().count { Rules.owner(s, it.index) == pid }
            return 1.0 + 0.15 * n
        }
        return 1.0
    }

    private fun auction(s: GameState, p: Player): Action {
        val a = s.auction ?: return Action.PassAuction(p.id)
        val price = Board.spaces[a.spaceIndex].purchasePrice() ?: 0
        val kindFactor = when (p.kind) {
            PlayerKind.AI_EASY -> 0.8
            PlayerKind.AI_HARD -> 1.1
            else -> 1.0
        }
        val maxBid = ((price * valueFactor(s, p.id, a.spaceIndex) * kindFactor).toInt() / 10_000) * 10_000
        val limit = minOf(maxBid, p.cash - reserve(p.kind))
        val minNext = if (a.currentBid == 0) Economy.AUCTION_STEP else a.currentBid + Economy.AUCTION_STEP
        val step = if (price >= 200_000) 20_000 else 10_000
        var bid = if (a.currentBid == 0) maxOf(Economy.AUCTION_STEP, (price / 2 / 10_000) * 10_000) else a.currentBid + step
        if (bid < minNext) bid = minNext
        val act = Action.Bid(p.id, bid)
        return if (bid <= limit && legal(s, act)) act else Action.PassAuction(p.id)
    }

    // ---- debt: sell buildings first, then mortgage, else give up ----
    private fun debt(s: GameState, p: Player): Action {
        val d = s.debts.first()
        if (p.cash >= d.amount) return Action.PayDebt
        for ((idx, ps) in s.properties) {
            if (ps.ownerId == p.id && ps.houses > 0) {
                val a = Action.SellBuilding(idx)
                if (legal(s, a)) return a
            }
        }
        for ((idx, ps) in s.properties) {
            if (ps.ownerId == p.id && !ps.mortgaged) {
                val a = Action.Mortgage(idx)
                if (legal(s, a)) return a
            }
        }
        return Action.DeclareBankruptcy(p.id)
    }

    // ---- trades ----
    private fun propValue(s: GameState, pid: Int, idx: Int, receiving: Boolean): Int {
        val sp = Board.spaces[idx]
        val price = sp.purchasePrice() ?: 0
        val st = s.properties.getValue(idx)
        var v = price.toDouble() * (if (st.mortgaged) 0.5 else 1.0)
        if (sp is Street) {
            val others = Board.streetsIn(sp.group).filter { it.index != idx }
            if (receiving) {
                if (others.all { Rules.owner(s, it.index) == pid }) v *= 1.6
                else if (others.any { Rules.owner(s, it.index) == pid }) v *= 1.15
            } else {
                if (others.any { Rules.owner(s, it.index) == pid }) v *= 1.2
                val proposer = s.trade?.fromId
                if (proposer != null && others.all { Rules.owner(s, it.index) == proposer }) v *= 1.8
            }
        }
        return v.toInt()
    }

    private fun trade(s: GameState, p: Player): Action {
        val o = s.trade ?: return Action.RejectTrade
        val gain = o.giveCash + o.giveProperties.sumOf { propValue(s, p.id, it, true) } + o.giveJailCards * 50_000
        val loss = o.takeCash + o.takeProperties.sumOf { propValue(s, p.id, it, false) } + o.takeJailCards * 50_000
        val need = when (p.kind) {
            PlayerKind.AI_EASY -> 0.9
            PlayerKind.AI_HARD -> 1.15
            else -> 1.0
        }
        return if (gain >= loss * need && legal(s, Action.AcceptTrade)) Action.AcceptTrade else Action.RejectTrade
    }
}
