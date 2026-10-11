"""Illustrative steady-year model; not a forecast or tax advice.
Run from any directory to reproduce the adjacent scenario CSV.
"""
import csv
from pathlib import Path

TARGET_AFTER_TAX = 500_000
ASSUMED_EFFECTIVE_TAX = 0.25
ANNUAL_PRICE = 79.99
MONTHLY_PRICE = 12.99
ANNUAL_SHARE = 0.70  # Share of average active paid subscriber-years, not checkout count.
REFUNDS = 0.03
STORE_FEE = 0.15  # Auto-renewing subscriptions using Google Play Billing.
REVENUECAT = 0.01  # Conservative proxy on gross tracked revenue; contract may differ.
ARPPU = ANNUAL_SHARE * ANNUAL_PRICE + (1 - ANNUAL_SHARE) * MONTHLY_PRICE * 12
NET_RECEIPTS = ARPPU * ((1 - REFUNDS) * (1 - STORE_FEE) - REVENUECAT)

# Cost per install is TOTAL annual free-user servicing cost divided by annual
# installs: a budgeting proxy that must include returning free users, not only new ones.
SCENARIOS = [
    dict(scenario='Lean / organic-led', paid_ai_per_month=0.50, paid_infra_support_per_month=0.30,
         new_payers_per_average_paid_user=0.60, blended_cac_per_new_payer=12,
         download_to_paid=0.04, free_service_budget_per_install=0.08, fixed_costs=120_000),
    dict(scenario='Mixed acquisition', paid_ai_per_month=1.50, paid_infra_support_per_month=0.50,
         new_payers_per_average_paid_user=1.00, blended_cac_per_new_payer=25,
         download_to_paid=0.03, free_service_budget_per_install=0.12, fixed_costs=180_000),
    dict(scenario='Heavy usage / expensive acquisition', paid_ai_per_month=3.00, paid_infra_support_per_month=0.50,
         new_payers_per_average_paid_user=1.20, blended_cac_per_new_payer=45,
         download_to_paid=0.02, free_service_budget_per_install=0.18, fixed_costs=180_000),
]

rows = []
for s in SCENARIOS:
    installs_per_paid_year = s['new_payers_per_average_paid_user'] / s['download_to_paid']
    acquisition = s['new_payers_per_average_paid_user'] * s['blended_cac_per_new_payer']
    free_cost = installs_per_paid_year * s['free_service_budget_per_install']
    contribution = NET_RECEIPTS - 12 * (s['paid_ai_per_month'] + s['paid_infra_support_per_month']) - acquisition - free_cost
    target_pre_tax = TARGET_AFTER_TAX / (1 - ASSUMED_EFFECTIVE_TAX)
    paid = (target_pre_tax + s['fixed_costs']) / contribution if contribution > 0 else None
    row = {**s, 'gross_per_average_paid_year': ARPPU, 'net_receipts_per_average_paid_year': NET_RECEIPTS,
           'contribution_per_average_paid_year': contribution,
           'target_average_paid_subscribers': paid,
           'target_annual_gross_revenue': paid * ARPPU if paid else None,
           'target_annual_installs': paid * installs_per_paid_year if paid else None,
           'target_new_payers_per_year': paid * s['new_payers_per_average_paid_user'] if paid else None,
           'target_pre_tax_profit': target_pre_tax if paid else None,
           'target_after_tax_profit': TARGET_AFTER_TAX if paid else None,
           'assumed_effective_tax_rate': ASSUMED_EFFECTIVE_TAX,
           'result': 'Illustrative target, not forecast' if paid else 'Negative unit contribution; no profitable scale under these assumptions'}
    rows.append({k: round(v, 4) if isinstance(v, float) else v for k, v in row.items()})

output = Path(__file__).with_name('profit-scenarios-2026-10-11.csv')
with output.open('w', newline='') as f:
    writer = csv.DictWriter(f, fieldnames=list(rows[0]), lineterminator="\n")
    writer.writeheader()
    writer.writerows(rows)
for r in rows:
    print(r['scenario'], 'contribution', r['contribution_per_average_paid_year'],
          'paid users', r['target_average_paid_subscribers'], 'revenue', r['target_annual_gross_revenue'],
          'installs', r['target_annual_installs'])
