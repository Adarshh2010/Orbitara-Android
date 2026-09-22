import re

with open('build_orbitara_deck_agency.py', 'r') as f:
    content = f.read()

# 1. Slide 4: replace phone_wheel_dark with phone_wheel_light
content = content.replace(
    'if os.path.exists("deck_assets/mockups/phone_wheel_dark.png"):\n        s4.shapes.add_picture("deck_assets/mockups/phone_wheel_dark.png", Inches(8.6), Inches(0.55), Inches(3.6), Inches(6.69))',
    'if os.path.exists("deck_assets/mockups/phone_wheel_light.png"):\n        s4.shapes.add_picture("deck_assets/mockups/phone_wheel_light.png", Inches(8.6), Inches(0.45), Inches(3.55), Inches(6.60))'
)

# 2. Slide 6: Left and right card layout with breathing room and no text overlap
old_slide6_block = '''    # Dossier phone mockup inside left card
    if os.path.exists("deck_assets/mockups/phone_dossier.png"):
        s6.shapes.add_picture("deck_assets/mockups/phone_dossier.png", Inches(1.15), Inches(2.55), Inches(2.1), Inches(3.9))

    # Dossier text inside left card
    dtb = s6.shapes.add_textbox(Inches(3.45), Inches(2.4), Inches(2.9), Inches(4.3))
    dtt = dtb.text_frame; dtt.word_wrap = True
    dtt.margin_left = dtt.margin_top = dtt.margin_right = dtt.margin_bottom = 0
    dp0 = dtt.paragraphs[0]
    dp0.text = "Archival Dossiers"
    dp0.font.name = F_EDIT; dp0.font.size = Pt(20); dp0.font.bold = True; dp0.font.color.rgb = C_TEXT
    dp0.space_after = Pt(14)

    dossier_bullets = [
        ("Natal Blueprint — $14.99", "25+ page personal keepsake compendium"),
        ("Compatibility — $9.99", "Deep synastry of paired planetary charts"),
        ("2027 Forecast — $15.00", "Full-year cyclical transit roadmap"),
        ("~85% Gross Margins", "High-margin digital & print-on-demand revenue"),
    ]
    for head, desc in dossier_bullets:
        p = dtt.add_paragraph()
        p.space_after = Pt(10)
        r1 = p.add_run(); r1.text = f"• {head}\\n"; r1.font.name = F_UI; r1.font.size = Pt(12); r1.font.bold = True; r1.font.color.rgb = C_TERRA
        r2 = p.add_run(); r2.text = f"  {desc}"; r2.font.name = F_UI; r2.font.size = Pt(11); r2.font.color.rgb = C_TEXT2

    # Right Card: Sound Sanctuary
    c2 = s6.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(6.8), Inches(2.2), Inches(5.6), Inches(4.8))
    c2.fill.solid(); c2.fill.fore_color.rgb = C_CARD; c2.line.color.rgb = C_BORDER; c2.line.width = Pt(1.0)

    # Sound phone mockup inside right card
    if os.path.exists("deck_assets/mockups/phone_sound.png"):
        s6.shapes.add_picture("deck_assets/mockups/phone_sound.png", Inches(7.05), Inches(2.55), Inches(2.1), Inches(3.9))

    # Sound text inside right card
    stb = s6.shapes.add_textbox(Inches(9.35), Inches(2.4), Inches(2.9), Inches(4.3))
    stt = stb.text_frame; stt.word_wrap = True
    stt.margin_left = stt.margin_top = stt.margin_right = stt.margin_bottom = 0
    sp0 = stt.paragraphs[0]
    sp0.text = "Sound Sanctuary"
    sp0.font.name = F_EDIT; sp0.font.size = Pt(20); sp0.font.bold = True; sp0.font.color.rgb = C_TEXT
    sp0.space_after = Pt(14)

    sound_bullets = [
        ("Circadian Audio —", "432Hz & 528Hz acoustic baths for morning & sleep"),
        ("Transit Pulse —", "60-second morning briefing on today's sky"),
        ("Daily Habit Loop —", "Core ritual driver yielding 338+ day streaks"),
        ("Retention Anchor —", "Transforms intermittent interest into daily usage"),
    ]
    for head, desc in sound_bullets:
        p = stt.add_paragraph()
        p.space_after = Pt(10)
        r1 = p.add_run(); r1.text = f"• {head}\\n"; r1.font.name = F_UI; r1.font.size = Pt(12); r1.font.bold = True; r1.font.color.rgb = C_SLATE
        r2 = p.add_run(); r2.text = f"  {desc}"; r2.font.name = F_UI; r2.font.size = Pt(11); r2.font.color.rgb = C_TEXT2'''

new_slide6_block = '''    # Dossier phone mockup inside left card (clean cutout, zero overlap)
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
        r1 = p.add_run(); r1.text = f"• {head}\\n"; r1.font.name = F_UI; r1.font.size = Pt(11.5); r1.font.bold = True; r1.font.color.rgb = C_TERRA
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
        r1 = p.add_run(); r1.text = f"• {head}\\n"; r1.font.name = F_UI; r1.font.size = Pt(11.5); r1.font.bold = True; r1.font.color.rgb = C_SLATE
        r2 = p.add_run(); r2.text = f"  {desc}"; r2.font.name = F_UI; r2.font.size = Pt(10.5); r2.font.color.rgb = C_TEXT2'''

assert old_slide6_block in content, "Slide 6 block not found in content"
content = content.replace(old_slide6_block, new_slide6_block)

# 3. Slide 11: Replace footer line
old_s11 = 'pp.text = "Horoscope  •  Tarot  •  Compatibility  •  Palmistry  •  Chat / Ask  •  Lunar Phases  •  Natal Charts  •  Vedic Jyotish  •  Sound  •  Dossiers"'
new_s11 = 'pp.text = "Horoscope  •  Tarot  •  Synastry & Compatibility  •  Palmistry  •  AI Astrologer  •  Lunar Transits  •  Natal Wheel  •  Wellness  •  Archival Dossiers"'

assert old_s11 in content, "Slide 11 text not found in content"
content = content.replace(old_s11, new_s11)

with open('build_orbitara_deck_agency.py', 'w') as f:
    f.write(content)

print("build_orbitara_deck_agency.py successfully updated!")
