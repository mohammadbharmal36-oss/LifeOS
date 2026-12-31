import os
from playwright.sync_api import sync_playwright
from pathlib import Path
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=os.getenv("CHROME"))
 p=b.new_page(viewport={'width':360,'height':760})
 p.on('pageerror',lambda e:print('ERROR',e))
 p.set_default_timeout(1600)
 p.goto(Path('assets/index.html').resolve().as_uri())
 print(p.inner_text('body')[:300])
 p.click('.ask')
 p.fill('[name=q]','Remind me to call Mom tomorrow at 6 pm')
 p.click('dialog .primary')
 assert p.input_value('[name=time]')=='18:00'
 p.click('dialog .primary')
 for t in [1,2,3]:
  p.evaluate('go('+str(t)+')')
  p.click('.add')
  p.fill('[name=title]',['','Study graphs','Read','Milk'][t])
  p.click('dialog .primary')
  p.click('article button')
 p.reload()
 assert '100%' in p.inner_text('body')
 p.evaluate('go(4)')
 print(p.inner_text('main'))
 p.click('header button')
 p.select_option('[name=theme]','Light')
 p.click('dialog .primary')
 p.reload()
 assert p.locator('body').get_attribute('class')=='light'
 assert p.evaluate('document.documentElement.scrollWidth')==360
 print('PASS')
 for t in [8,9]:
  p.evaluate('go('+str(t)+')')
  p.click('.add')
  p.fill('[name=title]','Practice trees')
  p.click('dialog .primary')
  assert 'Practice trees' in p.inner_text('main')
 p.evaluate('go(7)')
 p.click('main button')
 p.click('main button')
 p.reload()
 p.evaluate('go(7)')
 assert 'Resume' in p.inner_text('main')
 p.click('main button')
 p.evaluate('timer().at=Date.now()-10;tick()')
 assert '25 minutes today' in p.inner_text('main')
 print('Journal goals timer PASS')
