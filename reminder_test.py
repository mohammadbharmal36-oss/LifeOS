import os
from pathlib import Path
from playwright.sync_api import sync_playwright
with sync_playwright() as w:
    b=w.chromium.launch(executable_path=os.getenv("CHROME"))
    p=b.new_page(viewport={"width":360,"height":740})
    p.goto(Path("assets/index.html").resolve().as_uri())
    p.click("header button")
    p.fill("[name=habitTime]","19:30")
    p.select_option("[name=notifyJournal]","On")
    p.click("dialog .primary")
    p.evaluate("go(2)")
    p.click(".add")
    p.fill("[name=title]","Read")
    p.fill("[name=habitTime]","17:30")
    p.click("dialog .primary")
    p.reload()
    assert "17:30" in p.inner_text("main")
    assert p.evaluate("settings().habitTime==='19:30' && settings().notifyJournal==='On'")
    print("Reminder UI passed")
