from playwright.sync_api import sync_playwright
from pathlib import Path
import os
with sync_playwright() as w:
    b=w.chromium.launch(executable_path=os.getenv('CHROME'))
    p=b.new_page(viewport={'width':360,'height':760})
    errors=[]
    p.on('pageerror',lambda e: errors.append(str(e)))
    p.add_init_script("""window.Cloud={active:()=>!!window.connected,status:()=>window.connected?'Synced':'Local only',email:(m,p,c)=>{window.create=c;window.connected=!c},disconnect:()=>window.connected=false,refresh:()=>window.called=true}""")
    p.goto(Path('assets/index.html').resolve().as_uri())
    p.get_by_text('Account & backup').click()
    p.fill('[name=mail]','test@example.org')
    p.fill('[name=pass]','temporaryTest123')
    p.get_by_text("Create account").click()
    assert p.evaluate("window.create===true")
    p.fill("[name=pass]","temporaryTest123")
    p.get_by_text('Sign in',exact=True).click()
    p.get_by_text('Sync now').click(timeout=4500)
    assert p.evaluate('window.called')
    assert not errors,errors
    print('Account UI with simulated native bridge passed')
