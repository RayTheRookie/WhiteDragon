# Local casino rules and NPC audit

All Tokens are fictional, nonredeemable and local to this game. These tests do not operate any gambling service or purchase real stakes.

## Heads-up Hold'em
- Deck shuffle, blinds, effective-stack limits, legal actions, pot conservation, settlement, tie-breaks and existing position/style persistence are unchanged.
- NPC strategy receives only its own hole cards, public board and wager limits. A separate deterministic hypothetical sample of unseen cards estimates equity; river enumerates all compatible hypothetical rival pairs. The sampler cannot access the real player hole cards or real undealt deck.
- Actual call price is amount-to-call divided by pot after calling. Stronger visible betting pressure adjusts a generic hypothetical range, not the actual hidden player hand. Clearly overpriced weak hands fold; marginal decisions and raising/bluffing remain variable among four existing personalities. No guaranteed result, balance intervention or hidden payout adjustment.
- Test compares fast ranker with authoritative settlement evaluator over 18,000 random valid five/six/seven-card fixtures, then tests full model legal actions, style diversity, escrow and save restore.

## Blackjack
- Each **new round** independently shuffles six standard 52-card decks together, draws without replacement within the hand, and permits repeated ranks/suits from distinct physical decks. No redraw or targeted outcome.
- Dealer hits soft 17 and stands on hard 17 or any higher total. Blackjack (initial unsplit two-card 21) pays net 3:2, normal win 1:1, tie returns stake. Dealer checks natural at deal. Existing double-any-two and single split of equal blackjack-value cards, double after split except split aces, split aces one card per hand; no surrender, insurance or resplit.
- An already-started saved 52-card round is restored with its original single-deck S17 rule; next round uses the current six-deck H17 rule. Restore verifies complete multiplicities, position and dealt-card multiset, without changing ledger.
- Seeded fixture-based sampling estimates the long-run return for a fixed reference behavior; sample outcomes vary, and no exact edge is advertised from a finite simulation.
