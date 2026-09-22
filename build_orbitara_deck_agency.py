#!/usr/bin/env python3
"""
Orbitara Investor Deck — Clean Investor-Grade Edition
=====================================================
Inspired by Airbnb, Duolingo, Calm pitch decks.
Big punchy text. Short bullet points. No paragraphs. No fluff.
No financial projections. No manifesto. Pure product + market + moat.
"""

import os
import sys
from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor
from pptx.enum.text import PP_ALIGN
from pptx.enum.shapes import MSO_SHAPE

def build_agency_deck():
    prs = Presentation()
    prs.slide_width = Inches(13.333)
    prs.slide_height = Inches(7.5)
    blank_layout = prs.slide_layouts[6]

    # ── Color System ───────────────────────────────────────────────────────
    C_CANVAS = RGBColor(248, 245, 238)
    C_CARD = RGBColor(255, 255, 255)
    C_TEXT = RGBColor(28, 25, 23)
    C_TEXT2 = RGBColor(87, 83, 78)
    C_MUTED = RGBColor(140, 133, 123)
    C_GOLD = RGBColor(154, 123, 56)
    C_SLATE = RGBColor(56, 86, 122)
    C_TERRA = RGBColor(168, 72, 72)
    C_BORDER = RGBColor(214, 206, 191)
    C_DIVIDER = RGBColor(230, 224, 214)

    # ── Fonts ──────────────────────────────────────────────────────────────
    F_WORD = "Cinzel"
    F_EDIT = "Cormorant Garamond"
    F_UI = "DM Sans"
    TOTAL = 11

    # ── Helpers ────────────────────────────────────────────────────────────
    def canvas(slide, color=C_CANVAS):
        bg = slide.shapes.add_shape(MSO_SHAPE.RECTANGLE, 0, 0, Inches(13.333), Inches(7.5))
        bg.fill.solid()
        bg.fill.fore_color.rgb = color
        bg.line.fill.background()

    def eyebrow(slide, text, y=Inches(0.55)):
        b = slide.shapes.add_textbox(Inches(0.9), y, Inches(11.5), Inches(0.25))
        t = b.text_frame
        t.margin_left = t.margin_top = t.margin_right = t.margin_bottom = 0
        p = t.paragraphs[0]
        p.text = text.upper()
        p.font.name = F_UI
        p.font.size = Pt(10)
        p.font.bold = True
        p.font.color.rgb = C_GOLD

    def big_title(slide, text, y=Inches(0.82)):
        b = slide.shapes.add_textbox(Inches(0.9), y, Inches(11.5), Inches(0.7))
        t = b.text_frame
        t.margin_left = t.margin_top = t.margin_right = t.margin_bottom = 0
        p = t.paragraphs[0]
        p.text = text
        p.font.name = F_EDIT
        p.font.size = Pt(38)
        p.font.bold = True
        p.font.color.rgb = C_TEXT

    def accent_rule(slide, y=Inches(1.55), color=C_GOLD):
        r = slide.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0.9), y, Inches(0.9), Inches(0.035))
        r.fill.solid()
        r.fill.fore_color.rgb = color
        r.line.fill.background()

    def subtitle(slide, text, y=Inches(1.68)):
        b = slide.shapes.add_textbox(Inches(0.9), y, Inches(11.5), Inches(0.35))
        t = b.text_frame
        t.margin_left = t.margin_top = t.margin_right = t.margin_bottom = 0
        p = t.paragraphs[0]
        p.text = text
        p.font.name = F_UI
        p.font.size = Pt(14)
        p.font.color.rgb = C_TEXT2

    def bullet_block(slide, items, x, y, w, pt_size=Pt(13), lead_color=C_TERRA, space=Pt(18)):
        """Each item is (bold_lead, rest_text)"""
        b = slide.shapes.add_textbox(x, y, w, Inches(4.5))
        t = b.text_frame
        t.word_wrap = True
        t.margin_left = t.margin_top = t.margin_right = t.margin_bottom = 0
        first = True
        for lead, body in items:
            if first:
                p = t.paragraphs[0]
                first = False
            else:
                p = t.add_paragraph()
            p.space_after = space
            r1 = p.add_run()
            r1.text = f"• {lead} "
            r1.font.name = F_UI
            r1.font.size = pt_size
            r1.font.bold = True
            r1.font.color.rgb = lead_color
            r2 = p.add_run()
            r2.text = body
            r2.font.name = F_UI
            r2.font.size = pt_size
            r2.font.bold = False
            r2.font.color.rgb = C_TEXT2

    def header_set(slide, eye_text, title_text, sub_text, rule_color=C_GOLD):
        eyebrow(slide, eye_text)
        big_title(slide, title_text)
        accent_rule(slide, color=rule_color)
        subtitle(slide, sub_text)

    print("Building Clean Investor-Grade Orbitara Deck...")

    # =====================================================================
    # SLIDE 1: COVER
    # =====================================================================
    s1 = prs.slides.add_slide(blank_layout)
    canvas(s1)

    if os.path.exists("deck_assets/orbitara_webb.png"):
        s1.shapes.add_picture("deck_assets/orbitara_webb.png", Inches(0.9), Inches(0.9), Inches(5.6), Inches(5.7))

    if os.path.exists("deck_assets/orbitara_logo_gold.png"):
        s1.shapes.add_picture("deck_assets/orbitara_logo_gold.png", Inches(7.2), Inches(1.0), Inches(1.3), Inches(1.3))

    # Eyebrow kicker
    eb = s1.shapes.add_textbox(Inches(7.2), Inches(2.2), Inches(5.2), Inches(0.25))
    et = eb.text_frame
    et.margin_left = et.margin_top = et.margin_right = et.margin_bottom = 0
    ep = et.paragraphs[0]
    ep.text = "THE SUPER-APP FOR ASTROLOGY"
    ep.font.name = F_UI
    ep.font.size = Pt(10)
    ep.font.bold = True
    ep.font.color.rgb = C_GOLD

    # Wordmark
    wb = s1.shapes.add_textbox(Inches(7.2), Inches(2.5), Inches(5.2), Inches(0.4))
    wt = wb.text_frame
    wt.margin_left = wt.margin_top = wt.margin_right = wt.margin_bottom = 0
    wp = wt.paragraphs[0]
    wp.text = "O R B I T A R A"
    wp.font.name = F_WORD
    wp.font.size = Pt(18)
    wp.font.bold = True
    wp.font.color.rgb = C_GOLD

    # Hero Title
    hb = s1.shapes.add_textbox(Inches(7.2), Inches(3.0), Inches(5.5), Inches(1.4))
    ht = hb.text_frame
    ht.word_wrap = True
    ht.margin_left = ht.margin_top = ht.margin_right = ht.margin_bottom = 0
    hp = ht.paragraphs[0]
    hp.text = "The Last App\nfor Modern Astrology"
    hp.font.name = F_EDIT
    hp.font.size = Pt(36)
    hp.font.bold = True
    hp.font.color.rgb = C_TEXT

    # Accent line
    ln = s1.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(7.2), Inches(4.55), Inches(0.9), Inches(0.035))
    ln.fill.solid()
    ln.fill.fore_color.rgb = C_TERRA
    ln.line.fill.background()

    # One-liner subtitle
    sb = s1.shapes.add_textbox(Inches(7.2), Inches(4.75), Inches(5.3), Inches(0.5))
    st = sb.text_frame
    st.word_wrap = True
    st.margin_left = st.margin_top = st.margin_right = st.margin_bottom = 0
    sp = st.paragraphs[0]
    sp.text = "One app replaces five. Charts, guidance, dossiers, and rituals in one lifelong observatory."
    sp.font.name = F_UI
    sp.font.size = Pt(14)
    sp.font.color.rgb = C_TEXT2

    # =====================================================================
    # SLIDE 2: THE PROBLEM
    # =====================================================================
    s2 = prs.slides.add_slide(blank_layout)
    canvas(s2)
    header_set(s2, "The Problem", "Seekers Juggle 5 Disconnected Apps", 
               "No single app understands the whole person.", C_TERRA)

    bullet_block(s2, [
        ("Western Charts →", "TimePassages, Astro.com"),
        ("Daily Horoscopes →", "Co-Star, Sanctuary"),
        ("Vedic Calculations →", "Astrotalk, InstaAstro"),
        ("Relationship Synastry →", "The Pattern, NUiT"),
        ("Sleep & Sound →", "Calm, Insight Timer"),
    ], Inches(0.9), Inches(2.3), Inches(5.5), Pt(15), C_TERRA, Pt(22))

    # Right side: Big stat callout
    stat_box = s2.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(7.4), Inches(2.3), Inches(5.0), Inches(4.5))
    stat_box.fill.solid()
    stat_box.fill.fore_color.rgb = C_CARD
    stat_box.line.color.rgb = C_BORDER
    stat_box.line.width = Pt(1.0)

    sbt = stat_box.text_frame
    sbt.word_wrap = True
    sbt.margin_left = sbt.margin_right = Inches(0.5)
    sbt.margin_top = Inches(0.5)

    stats = [
        ("$60–$150/yr", "spent across fragmented subscriptions"),
        ("Zero memory", "between apps — context lost every switch"),
        ("$20–$100/call", "predatory per-minute hotlines"),
        ("5 apps, 5 logins", "no unified personal profile"),
    ]
    first = True
    for big, small in stats:
        if first:
            p = sbt.paragraphs[0]
            first = False
        else:
            p = sbt.add_paragraph()
        p.space_after = Pt(6)
        r1 = p.add_run()
        r1.text = big
        r1.font.name = F_EDIT
        r1.font.size = Pt(28)
        r1.font.bold = True
        r1.font.color.rgb = C_TERRA

        p2 = sbt.add_paragraph()
        p2.text = small
        p2.font.name = F_UI
        p2.font.size = Pt(13)
        p2.font.color.rgb = C_TEXT2
        p2.space_after = Pt(20)

    # =====================================================================
    # SLIDE 3: THE SOLUTION — SUPER-APP FEATURE GRID
    # =====================================================================
    s3 = prs.slides.add_slide(blank_layout)
    canvas(s3)
    header_set(s3, "The Solution", "The Orbitara Super-App",
               "One profile. Eight dimensions. The only app a seeker ever needs.", C_GOLD)

    # 8-feature grid: 4 left, 4 right — each with emoji icon + bold name + one-line descriptor
    features_left = [
        ("☽", "Horoscope",     "Daily & weekly celestial transit briefings"),
        ("✦", "Natal Charts",  "Dual Western Placidus + Vedic Kundali wheel"),
        ("♥", "Compatibility", "Full synastry report for any two people"),
        ("◈", "Palmistry",     "Guided palm scanning & biometric line reading"),
    ]
    features_right = [
        ("◎", "Ask",           "Chart-grounded guidance with persistent memory"),
        ("☯", "Tarot",         "Daily card pulls with celestial interpretation"),
        ("⟐", "Lunar Phases", "Real-time moon calendar + ritual timing"),
        ("♪", "Sound Ritual", "Circadian ambient audio for morning & sleep"),
    ]

    def feature_row(slide, icon, name, desc, x, y, name_color):
        b = slide.shapes.add_textbox(x, y, Inches(5.2), Inches(0.55))
        t = b.text_frame
        t.word_wrap = False
        t.margin_left = t.margin_top = t.margin_right = t.margin_bottom = 0
        p = t.paragraphs[0]
        r0 = p.add_run(); r0.text = f"{icon}  "; r0.font.name = F_UI; r0.font.size = Pt(17); r0.font.color.rgb = name_color; r0.font.bold = True
        r1 = p.add_run(); r1.text = f"{name}  "; r1.font.name = F_UI; r1.font.size = Pt(17); r1.font.bold = True; r1.font.color.rgb = C_TEXT
        r2 = p.add_run(); r2.text = f"— {desc}"; r2.font.name = F_UI; r2.font.size = Pt(13); r2.font.color.rgb = C_TEXT2

    left_colors  = [C_GOLD, C_SLATE, C_TERRA, C_GOLD]
    right_colors = [C_TERRA, C_GOLD, C_SLATE, C_TERRA]

    for i, ((icon, name, desc), color) in enumerate(zip(features_left, left_colors)):
        feature_row(s3, icon, name, desc, Inches(0.9), Inches(2.2 + i * 0.72), color)

    # Vertical divider between columns
    vdiv = s3.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(6.667), Inches(2.1), Inches(0.025), Inches(3.1))
    vdiv.fill.solid(); vdiv.fill.fore_color.rgb = C_DIVIDER; vdiv.line.fill.background()

    for i, ((icon, name, desc), color) in enumerate(zip(features_right, right_colors)):
        feature_row(s3, icon, name, desc, Inches(7.0), Inches(2.2 + i * 0.72), color)

    # Bottom banner
    ban = s3.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0.9), Inches(5.65), Inches(11.533), Inches(0.75))
    ban.fill.solid()
    ban.fill.fore_color.rgb = C_CARD
    ban.line.color.rgb = C_BORDER
    ban.line.width = Pt(1.0)
    bant = ban.text_frame
    bant.margin_top = Inches(0.15)
    banp = bant.paragraphs[0]
    banp.alignment = PP_ALIGN.CENTER
    banp.text = "THE LAST APP FOR ASTROLOGY — ONE OBSERVATORY REPLACING THE ENTIRE FRAGMENTED STACK"
    banp.font.name = F_UI
    banp.font.size = Pt(12)
    banp.font.bold = True
    banp.font.color.rgb = C_GOLD

    # =====================================================================
    # SLIDE 4: DUAL NATAL ENGINE
    # =====================================================================
    s4 = prs.slides.add_slide(blank_layout)
    canvas(s4)
    header_set(s4, "Product Deep Dive", "Dual Natal Engine",
               "Western Placidus + Eastern Vedic Kundali in one unified profile.", C_SLATE)

    bullet_block(s4, [
        ("Arc-Minute Precision —", "Swiss Ephemeris (NASA JPL) mathematical accuracy"),
        ("Western Placidus —", "Full interactive wheel, aspects, dignities, house placements"),
        ("Vedic Jyotish —", "Lagna, Navamsha, Vimshottari Dasha planetary periods"),
        ("Live Transits —", "Real-time planetary tracking overlaid on natal positions"),
        ("Interactive Wheel Explorer —", "Zoomable arc-minute chart with glyphs and aspect lines"),
    ], Inches(0.9), Inches(2.3), Inches(7.2), Pt(14), C_SLATE, Pt(22))

    # Full natal wheel chart screenshot (exact aspect ratio: 3.5w x 6.5h)
    if os.path.exists("deck_assets/mockups/phone_wheel_light.png"):
        s4.shapes.add_picture("deck_assets/mockups/phone_wheel_light.png", Inches(8.6), Inches(0.45), Inches(3.55), Inches(6.60))

    # =====================================================================
    # SLIDE 5: CONVERSATIONAL ASTROLOGER
    # =====================================================================
    s5 = prs.slides.add_slide(blank_layout)
    canvas(s5)
    header_set(s5, "Product Deep Dive", "Ask the Astrologer",
               "Private guidance anchored in your actual chart — not generic horoscopes.", C_GOLD)

    # Phone mockup with natural aspect ratio (2.8w x 5.2h)
    if os.path.exists("deck_assets/mockups/phone_ask_dark.png"):
        s5.shapes.add_picture("deck_assets/mockups/phone_ask_dark.png", Inches(1.2), Inches(1.8), Inches(2.8), Inches(5.2))

    bullet_block(s5, [
        ("Chart-Grounded —", "Reads your exact natal houses, transits, and dashas before answering"),
        ("Persistent Memory —", "Remembers every conversation, relationship, and question forever"),
        ("Relationship Synastry —", "Paired chart analysis for any two people with custom guidance"),
        ("No Per-Minute Fees —", "Predictable Pro subscription or transparent Question Packs"),
        ("Reflective, Not Predictive —", "Psychological insight and clarity over fortune-telling gimmicks"),
    ], Inches(4.7), Inches(2.3), Inches(7.7), Pt(14), C_GOLD, Pt(22))

    # =====================================================================
    # SLIDE 6: DOSSIERS & SOUND SANCTUARY (CLEAN SIDE-BY-SIDE CARDS)
    # =====================================================================
    s6 = prs.slides.add_slide(blank_layout)
    canvas(s6)
    header_set(s6, "Product Deep Dive", "Dossiers & Sound Sanctuary",
               "High-ticket print products + daily habit-forming audio rituals.", C_TERRA)

    # Left Card: Archival Print Dossiers
    c1 = s6.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0.9), Inches(2.2), Inches(5.6), Inches(4.8))
    c1.fill.solid(); c1.fill.fore_color.rgb = C_CARD; c1.line.color.rgb = C_BORDER; c1.line.width = Pt(1.0)

    # Dossier phone mockup inside left card (clean cutout, zero overlap)
    if os.path.exists("deck_assets/mockups/phone_dossier.png"):
        s6.shapes.add_picture("deck_assets/mockups/phone_dossier.png", Inches(1.10), Inches(2.55), Inches(1.95), Inches(4.10))

    # Dossier text inside left card (spacious 3.1" column with ample breathing room)
    dtb = s6.shapes.add_textbox(Inches(3.25), Inches(2.4), Inches(3.10), Inches(4.3))
    dtt = dtb.text_frame; dtt.word_wrap = True
    dtt.margin_left = dtt.margin_top = dtt.margin_right = dtt.margin_bottom = 0
    dp0 = dtt.paragraphs[0]
    dp0.text = "Archival Dossiers"
    dp0.font.name = F_EDIT; dp0.font.size = Pt(19); dp0.font.bold = True; dp0.font.color.rgb = C_TEXT
    dp0.space_after = Pt(12)

    dossier_bullets = [
        ("Natal Blueprint — $14.99", "25+ page personal keepsake compendium"),
        ("Compatibility — $9.99", "Deep synastry of paired planetary charts"),
        ("2027 Forecast — $15.00", "Full-year cyclical transit roadmap"),
        ("~85% Gross Margins", "High-margin digital & print-on-demand revenue"),
    ]
    for head, desc in dossier_bullets:
        p = dtt.add_paragraph()
        p.space_after = Pt(8)
        r1 = p.add_run(); r1.text = f"• {head}\n"; r1.font.name = F_UI; r1.font.size = Pt(11.5); r1.font.bold = True; r1.font.color.rgb = C_TERRA
        r2 = p.add_run(); r2.text = f"  {desc}"; r2.font.name = F_UI; r2.font.size = Pt(10.5); r2.font.color.rgb = C_TEXT2

    # Right Card: Sound Sanctuary
    c2 = s6.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(6.8), Inches(2.2), Inches(5.6), Inches(4.8))
    c2.fill.solid(); c2.fill.fore_color.rgb = C_CARD; c2.line.color.rgb = C_BORDER; c2.line.width = Pt(1.0)

    # Sound phone mockup inside right card (clean cutout, matching left card)
    if os.path.exists("deck_assets/mockups/phone_sound.png"):
        s6.shapes.add_picture("deck_assets/mockups/phone_sound.png", Inches(7.00), Inches(2.55), Inches(1.95), Inches(4.10))

    # Sound text inside right card (spacious 3.1" column)
    stb = s6.shapes.add_textbox(Inches(9.15), Inches(2.4), Inches(3.10), Inches(4.3))
    stt = stb.text_frame; stt.word_wrap = True
    stt.margin_left = stt.margin_top = stt.margin_right = stt.margin_bottom = 0
    sp0 = stt.paragraphs[0]
    sp0.text = "Sound Sanctuary"
    sp0.font.name = F_EDIT; sp0.font.size = Pt(19); sp0.font.bold = True; sp0.font.color.rgb = C_TEXT
    sp0.space_after = Pt(12)

    sound_bullets = [
        ("Circadian Audio —", "432Hz & 528Hz acoustic baths for morning & sleep"),
        ("Transit Pulse —", "60-second morning briefing on today's sky"),
        ("Daily Habit Loop —", "Core ritual driver yielding 338+ day streaks"),
        ("Retention Anchor —", "Transforms intermittent interest into daily usage"),
    ]
    for head, desc in sound_bullets:
        p = stt.add_paragraph()
        p.space_after = Pt(8)
        r1 = p.add_run(); r1.text = f"• {head}\n"; r1.font.name = F_UI; r1.font.size = Pt(11.5); r1.font.bold = True; r1.font.color.rgb = C_SLATE
        r2 = p.add_run(); r2.text = f"  {desc}"; r2.font.name = F_UI; r2.font.size = Pt(10.5); r2.font.color.rgb = C_TEXT2

    # =====================================================================
    # SLIDE 7: MARKET OPPORTUNITY
    # =====================================================================
    s7 = prs.slides.add_slide(blank_layout)
    canvas(s7)
    header_set(s7, "Market Opportunity", "A Massive, Proven Market",
               "Astrology is not niche — it's a multi-billion dollar consumer category.", C_GOLD)

    market_stats = [
        ("$3.9B", "Global astrology\napp market (2024)", C_GOLD),
        ("70M+", "North Americans engage\nwith astrology annually", C_TERRA),
        ("37%", "U.S. adults under 30\nactively believe in astrology", C_SLATE),
    ]

    for i, (num, label, color) in enumerate(market_stats):
        cx = Inches(0.9 + i * 4.1)
        # Big number
        nb = s7.shapes.add_textbox(cx, Inches(2.5), Inches(3.6), Inches(0.8))
        nt = nb.text_frame
        nt.margin_left = nt.margin_top = nt.margin_right = nt.margin_bottom = 0
        np = nt.paragraphs[0]
        np.text = num
        np.font.name = F_EDIT
        np.font.size = Pt(56)
        np.font.bold = True
        np.font.color.rgb = color

        # Label
        lb = s7.shapes.add_textbox(cx, Inches(3.5), Inches(3.6), Inches(0.8))
        lt = lb.text_frame
        lt.word_wrap = True
        lt.margin_left = lt.margin_top = lt.margin_right = lt.margin_bottom = 0
        lp = lt.paragraphs[0]
        lp.text = label
        lp.font.name = F_UI
        lp.font.size = Pt(15)
        lp.font.color.rgb = C_TEXT2

    # Bottom: competitor proof box
    proof = s7.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0.9), Inches(5.0), Inches(11.533), Inches(1.8))
    proof.fill.solid()
    proof.fill.fore_color.rgb = C_CARD
    proof.line.color.rgb = C_BORDER
    proof.line.width = Pt(1.0)

    pt = proof.text_frame
    pt.word_wrap = True
    pt.margin_left = pt.margin_right = Inches(0.5)
    pt.margin_top = Inches(0.3)

    pp1 = pt.paragraphs[0]
    pp1.text = "COMPETITORS PROVING THE MARKET"
    pp1.font.name = F_UI
    pp1.font.size = Pt(11)
    pp1.font.bold = True
    pp1.font.color.rgb = C_GOLD
    pp1.space_after = Pt(12)

    comp_data = [
        ("Astrotalk", "₹1,176 Cr (~$140M) FY25 revenue • 85% YoY growth • $1B+ unicorn valuation"),
        ("Co-Star", "4.3M monthly active users • $21M total funding • Acquired by Midjourney (2026)"),
        ("Nebula", "#1 grossing U.S. horoscope app (2023) • $7M+ in-app revenue • 3.9M downloads"),
    ]
    for name, data in comp_data:
        p = pt.add_paragraph()
        p.space_after = Pt(8)
        r1 = p.add_run()
        r1.text = f"{name}  "
        r1.font.name = F_UI
        r1.font.size = Pt(13)
        r1.font.bold = True
        r1.font.color.rgb = C_TEXT
        r2 = p.add_run()
        r2.text = data
        r2.font.name = F_UI
        r2.font.size = Pt(12)
        r2.font.color.rgb = C_TEXT2

    # =====================================================================
    # SLIDE 8: COMPETITIVE LANDSCAPE
    # =====================================================================
    s8 = prs.slides.add_slide(blank_layout)
    canvas(s8)
    header_set(s8, "Competitive Advantage", "Orbitara vs. The Market",
               "The only app that consolidates all five dimensions into one super-app.", C_SLATE)

    table_shape = s8.shapes.add_table(8, 6, Inches(0.9), Inches(2.2), Inches(11.533), Inches(4.5))
    table = table_shape.table
    table.columns[0].width = Inches(2.933)
    table.columns[1].width = Inches(1.8)
    table.columns[2].width = Inches(1.7)
    table.columns[3].width = Inches(1.7)
    table.columns[4].width = Inches(1.7)
    table.columns[5].width = Inches(1.7)

    headers = ["", "ORBITARA", "Co-Star", "Astrotalk", "Nebula", "The Pattern"]
    for j, h in enumerate(headers):
        cell = table.cell(0, j)
        cell.fill.solid()
        cell.fill.fore_color.rgb = C_TEXT if j != 1 else C_GOLD
        p = cell.text_frame.paragraphs[0]
        p.text = h
        p.alignment = PP_ALIGN.CENTER if j > 0 else PP_ALIGN.LEFT
        p.font.name = F_UI
        p.font.size = Pt(11)
        p.font.bold = True
        p.font.color.rgb = RGBColor(255, 255, 255)

    rows_data = [
        ("Category", "★ Super-App", "Social Snippets", "Call Center", "Quiz Funnel", "Personality Feed"),
        ("Western + Vedic Charts", "✓ Both Unified", "Western Only", "Vedic Only", "Western Only", "Hidden"),
        ("Chart-Grounded Guidance (Ask)", "✓ Chart-Grounded", "— Static Text", "Human Calls ($)", "Generic", "— Cards"),
        ("Archival Print Reports", "✓ PDF Dossiers", "— None", "Partial", "— None", "— None"),
        ("Sound & Rituals", "✓ Circadian Audio", "— None", "— None", "— None", "— None"),
        ("Transparent Pricing", "✓ Store SKUs", "✓ IAP", "Per-Minute $$", "Dark Patterns", "✓ IAP"),
        ("Privacy-First", "✓ Local Context", "✓ Private", "Shared Centers", "Marketing", "✓ Private"),
    ]

    for i, row in enumerate(rows_data):
        for j, val in enumerate(row):
            cell = table.cell(i+1, j)
            cell.fill.solid()
            if j == 1:
                cell.fill.fore_color.rgb = RGBColor(253, 248, 237)
            elif i % 2 == 0:
                cell.fill.fore_color.rgb = RGBColor(255, 255, 255)
            else:
                cell.fill.fore_color.rgb = C_CANVAS
            p = cell.text_frame.paragraphs[0]
            p.text = val
            p.alignment = PP_ALIGN.CENTER if j > 0 else PP_ALIGN.LEFT
            p.font.name = F_UI
            p.font.size = Pt(11)
            if j == 1:
                p.font.bold = True
                p.font.color.rgb = C_GOLD
            elif j == 0:
                p.font.bold = True
                p.font.color.rgb = C_TEXT
            else:
                p.font.color.rgb = C_TEXT2

    # =====================================================================
    # SLIDE 9: BUSINESS MODEL
    # =====================================================================
    s9 = prs.slides.add_slide(blank_layout)
    canvas(s9)
    header_set(s9, "Revenue Architecture", "How Orbitara Makes Money",
               "Three revenue engines driving predictable, high-margin growth.", C_GOLD)

    engines = [
        ("Pro Subscription", [
            ("Weekly — $8.99", ""),
            ("Monthly — $12.99", ""),
            ("Yearly — 40% discount", ""),
            ("Full access →", "Charts, Horoscope, Ask, Tarot, Sound & more"),
        ], C_GOLD),
        ("Question Packs", [
            ("4 questions", "— try before you subscribe"),
            ("12 questions", "— casual seekers"),
            ("20 questions", "— popular tier"),
            ("40 questions", "— power users"),
        ], C_SLATE),
        ("Print Dossiers", [
            ("Compatibility — $9.99", ""),
            ("Natal Blueprint — $14.99", ""),
            ("2027 Forecast — $15.00", ""),
            ("~85% gross margins", ""),
        ], C_TERRA),
    ]

    for i, (title, items, color) in enumerate(engines):
        px = Inches(0.9 + i * 4.1)
        pw = Inches(3.6)

        # Color bar
        bar = s9.shapes.add_shape(MSO_SHAPE.RECTANGLE, px, Inches(2.35), pw, Inches(0.06))
        bar.fill.solid()
        bar.fill.fore_color.rgb = color
        bar.line.fill.background()

        # Title
        tb = s9.shapes.add_textbox(px, Inches(2.55), pw, Inches(0.5))
        tt = tb.text_frame
        tt.margin_left = tt.margin_top = tt.margin_right = tt.margin_bottom = 0
        tp = tt.paragraphs[0]
        tp.text = title
        tp.font.name = F_EDIT
        tp.font.size = Pt(26)
        tp.font.bold = True
        tp.font.color.rgb = C_TEXT

        # Items
        ib = s9.shapes.add_textbox(px, Inches(3.2), pw, Inches(3.0))
        it = ib.text_frame
        it.word_wrap = True
        it.margin_left = it.margin_top = it.margin_right = it.margin_bottom = 0

        first_item = True
        for lead, body in items:
            if first_item:
                p = it.paragraphs[0]
                first_item = False
            else:
                p = it.add_paragraph()
            p.space_after = Pt(14)
            r1 = p.add_run()
            r1.text = f"• {lead} "
            r1.font.name = F_UI
            r1.font.size = Pt(14)
            r1.font.bold = True
            r1.font.color.rgb = color
            if body:
                r2 = p.add_run()
                r2.text = body
                r2.font.name = F_UI
                r2.font.size = Pt(14)
                r2.font.color.rgb = C_TEXT2

    # Bottom funnel
    funnel = s9.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0.9), Inches(5.8), Inches(11.533), Inches(0.65))
    funnel.fill.solid()
    funnel.fill.fore_color.rgb = C_CARD
    funnel.line.color.rgb = C_BORDER
    funnel.line.width = Pt(1.0)
    ft = funnel.text_frame
    ft.margin_top = Inches(0.1)
    fp = ft.paragraphs[0]
    fp.alignment = PP_ALIGN.CENTER
    fp.text = "FREE → QUESTION PACKS → DOSSIERS → PRO SUBSCRIPTION → ANNUAL RENEWAL"
    fp.font.name = F_UI
    fp.font.size = Pt(12)
    fp.font.bold = True
    fp.font.color.rgb = C_GOLD

    # =====================================================================
    # SLIDE 10: ROADMAP
    # =====================================================================
    s10 = prs.slides.add_slide(blank_layout)
    canvas(s10)
    header_set(s10, "Execution", "Product Roadmap",
               "Disciplined, phased rollout focused on product-market fit.", C_GOLD)

    phases = [
        ("MONTHS 1–6", "Android Launch", [
            ("Swiss Ephemeris engine live on Play Store", ""),
            ("Test question packs + dossier conversions", ""),
            ("Organic creator partnerships", ""),
        ], C_GOLD),
        ("MONTHS 7–12", "iOS + Viral Synastry", [
            ("Native iOS launch for high-ARPU users", ""),
            ("Synastry sharing + dossier gifting", ""),
            ("Target: 25K active Pro members", ""),
        ], C_SLATE),
        ("MONTHS 13–18", "Global Scale", [
            ("Hindi localization for Indian Vedic market", ""),
            ("Spanish expansion for LatAm wellness", ""),
            ("Target: 50K+ active Pro members", ""),
        ], C_TERRA),
    ]

    for i, (time, title, items, color) in enumerate(phases):
        px = Inches(0.9 + i * 4.1)
        pw = Inches(3.6)

        # Phase kicker
        kb = s10.shapes.add_textbox(px, Inches(2.35), pw, Inches(0.3))
        kt = kb.text_frame
        kt.margin_left = kt.margin_top = kt.margin_right = kt.margin_bottom = 0
        kp = kt.paragraphs[0]
        kp.text = time
        kp.font.name = F_UI
        kp.font.size = Pt(11)
        kp.font.bold = True
        kp.font.color.rgb = color

        # Title
        tb = s10.shapes.add_textbox(px, Inches(2.7), pw, Inches(0.5))
        tt = tb.text_frame
        tt.margin_left = tt.margin_top = tt.margin_right = tt.margin_bottom = 0
        tp = tt.paragraphs[0]
        tp.text = title
        tp.font.name = F_EDIT
        tp.font.size = Pt(24)
        tp.font.bold = True
        tp.font.color.rgb = C_TEXT

        # Divider
        div = s10.shapes.add_shape(MSO_SHAPE.RECTANGLE, px, Inches(3.3), Inches(1.0), Inches(0.025))
        div.fill.solid()
        div.fill.fore_color.rgb = color
        div.line.fill.background()

        # Items
        ib = s10.shapes.add_textbox(px, Inches(3.5), pw, Inches(1.8))
        it = ib.text_frame
        it.word_wrap = True
        it.margin_left = it.margin_top = it.margin_right = it.margin_bottom = 0

        first_item = True
        for lead, body in items:
            if first_item:
                p = it.paragraphs[0]
                first_item = False
            else:
                p = it.add_paragraph()
            p.space_after = Pt(10)
            r1 = p.add_run()
            r1.text = f"• {lead}"
            r1.font.name = F_UI
            r1.font.size = Pt(13)
            r1.font.bold = False
            r1.font.color.rgb = C_TEXT2

    # Bottom milestone card
    m_box = s10.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(0.9), Inches(5.45), Inches(11.533), Inches(1.2))
    m_box.fill.solid(); m_box.fill.fore_color.rgb = C_CARD; m_box.line.color.rgb = C_BORDER; m_box.line.width = Pt(1.0)
    mt = m_box.text_frame; mt.word_wrap = True; mt.margin_left = mt.margin_right = Inches(0.4); mt.margin_top = Inches(0.18)
    mp1 = mt.paragraphs[0]
    mp1.text = "CORE EXECUTION PRINCIPLE"
    mp1.font.name = F_UI; mp1.font.size = Pt(10); mp1.font.bold = True; mp1.font.color.rgb = C_GOLD; mp1.space_after = Pt(4)
    mp2 = mt.add_paragraph()
    mp2.text = "Consolidate the entire fragmented stack into one lifelong observatory. Focus relentlessly on product excellence, high organic retention, and transparent consumer trust."
    mp2.font.name = F_UI; mp2.font.size = Pt(12); mp2.font.color.rgb = C_TEXT2

    # =====================================================================
    # SLIDE 11: CLOSING — CLEAN LUXURY BRAND LOCKUP (NO BLACK BAND, NO CONTACTS)
    # =====================================================================
    s11 = prs.slides.add_slide(blank_layout)
    canvas(s11)

    # Centered Logo on luxury canvas
    if os.path.exists("deck_assets/orbitara_logo_gold.png"):
        s11.shapes.add_picture("deck_assets/orbitara_logo_gold.png", Inches(5.867), Inches(1.15), Inches(1.6), Inches(1.6))

    # Wordmark centered
    wb = s11.shapes.add_textbox(Inches(1.0), Inches(2.95), Inches(11.333), Inches(0.45))
    wt = wb.text_frame
    wt.margin_left = wt.margin_top = wt.margin_right = wt.margin_bottom = 0
    wp = wt.paragraphs[0]
    wp.alignment = PP_ALIGN.CENTER
    wp.text = "O R B I T A R A"
    wp.font.name = F_WORD
    wp.font.size = Pt(18)
    wp.font.bold = True
    wp.font.color.rgb = C_GOLD

    # Big vision statement centered
    vb = s11.shapes.add_textbox(Inches(1.0), Inches(3.55), Inches(11.333), Inches(0.8))
    vt = vb.text_frame
    vt.margin_left = vt.margin_top = vt.margin_right = vt.margin_bottom = 0
    vp = vt.paragraphs[0]
    vp.alignment = PP_ALIGN.CENTER
    vp.text = "The last app for modern astrology."
    vp.font.name = F_EDIT
    vp.font.size = Pt(38)
    vp.font.bold = True
    vp.font.color.rgb = C_TEXT

    # Super-app features centered line
    pb = s11.shapes.add_textbox(Inches(1.0), Inches(4.55), Inches(11.333), Inches(0.4))
    pt = pb.text_frame
    pt.margin_left = pt.margin_top = pt.margin_right = pt.margin_bottom = 0
    pp = pt.paragraphs[0]
    pp.alignment = PP_ALIGN.CENTER
    pp.text = "Horoscope  •  Tarot  •  Synastry & Compatibility  •  Palmistry  •  The Astrologer  •  Lunar Transits  •  Natal Wheel  •  Wellness  •  Archival Dossiers"
    pp.font.name = F_UI
    pp.font.size = Pt(11.5)
    pp.font.bold = True
    pp.font.color.rgb = C_SLATE

    # Accent rule centered
    rule_w = Inches(1.0)
    rule_x = Inches((13.333 - 1.0) / 2)
    ru = s11.shapes.add_shape(MSO_SHAPE.RECTANGLE, rule_x, Inches(5.15), rule_w, Inches(0.035))
    ru.fill.solid()
    ru.fill.fore_color.rgb = C_TERRA
    ru.line.fill.background()

    # Vision line centered (clean, no contact details)
    cb = s11.shapes.add_textbox(Inches(1.0), Inches(5.35), Inches(11.333), Inches(0.4))
    ct = cb.text_frame
    ct.margin_left = ct.margin_top = ct.margin_right = ct.margin_bottom = 0
    cp = ct.paragraphs[0]
    cp.alignment = PP_ALIGN.CENTER
    cp.text = "One observatory. One profile. For life."
    cp.font.name = F_UI
    cp.font.size = Pt(15)
    cp.font.color.rgb = C_TEXT2

    # Save
    prs.save("Orbitara_Investor_Deck.pptx")
    print(f"Generated Orbitara_Investor_Deck.pptx with {len(prs.slides)} slides!")

if __name__ == "__main__":
    build_agency_deck()
