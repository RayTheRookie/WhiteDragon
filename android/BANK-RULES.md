# Local town bank 4.14.5

All values below refer only to offline fictional game Tokens. The 8% benchmark is an effective 8-hour game return, not an annual real-world rate.

| Contract | Term | Maturity return | Early withdrawal | 24h illustrative reinvested return |
|---|---|---|---|---|
| 微光储蓄 | flexible | 0.7% per completed hour, max 24h | none | 18.22% hourly reinvest, 16.8% passive |
| 晨曦定期 | 4h | 3.5% | 1% | 22.93% |
| 月光成长 | 8h | 8% | 2% | 25.97% |
| 龙宫金库 | 24h | 32% | 5% | 32% |
| 流星基金 | 6h | expected 9.7%, max25%, max loss50% | 4% | expected 44.82% |
| 星海探险 | 12h | expected 24.7%, max80%, max loss100% | 8% | expected 55.50% |

Compounding is illustrative, assumes immediate reinvestment at unchanged terms and ignores integer rounding, deposit/wallet caps and individual risk outcomes. No automatic renewal. Early payout on locked positions is principal minus rounded-up fee, no interest. Positive returns round down. Minimum new deposit 500; loan minimum remains 100. New 24h collateralized loans charge fixed 36%, even when repaid sooner; still 60% resale value and non-recourse. Loan rate exceeds every guaranteed 24-hour equivalent.

Risk outcomes (rate : probability percent): 6h +25:40, +8:35, -8:20, -25:4, -50:1; 12h +80:35, +22:30, -15:20, -35:10, -60:4, -100:1. Expected figures do not guarantee gain. Rate is committed on deposit, not rerolled on restart. The old IDs 0–9 and old risk commitments are unchanged, but unavailable for new deposits. v1/v2 serialized positions preserve exact original rates; v2 loans preserve 8% in the v3 serialization, including repaid collateral held for claim. No other economy change.
