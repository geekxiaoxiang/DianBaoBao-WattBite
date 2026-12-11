const fs=require('fs');
const path=require('path');
const {chromium}=require('playwright');
(async()=>{
  const folder=__dirname;
  const browser=await chromium.launch({channel:'msedge',headless:true});
  const page=await browser.newPage({viewport:{width:736,height:850}});
  const errors=[];
  page.on('pageerror',error=>errors.push(error.message));
  await page.route('**/*',route=>route.abort());
  await page.setContent(fs.readFileSync(path.join(folder,'secondary-ui-directions.html'),'utf8'));
  const sections=page.locator('[data-variant]');
  if(await sections.count()!==3)throw new Error('Missing variants');
  for(const width of [736,320]){
    await page.setViewportSize({width,height:850});
    for(let i=0;i<3;i++){
      await sections.evaluateAll((nodes,index)=>nodes.forEach((node,j)=>node.hidden=j!==index),i);
      const section=sections.nth(i);
      for(const scene of ['alert','adapter']){
        await page.locator('#dbb-scene-choice').selectOption(scene);
        const geometry=await section.locator('.dbb-phone').evaluate(phone=>{
          const p=phone.getBoundingClientRect(),m=phone.querySelector('.dbb-panel').getBoundingClientRect();
          return {phone:{top:p.top,bottom:p.bottom,left:p.left,right:p.right},panel:{top:m.top,bottom:m.bottom,left:m.left,right:m.right},overflow:document.documentElement.scrollWidth>innerWidth};
        });
        if(geometry.panel.top<geometry.phone.top||geometry.panel.bottom>geometry.phone.bottom+1||geometry.panel.left<geometry.phone.left||geometry.panel.right>geometry.phone.right+1||geometry.overflow)throw new Error(JSON.stringify({width,i,scene,geometry}));
        if(width===736)await section.screenshot({path:path.join(folder,`direction-${i+1}-${scene}.png`)});
      }
      await page.locator('#dbb-scene-choice').selectOption('alert');
      await section.locator('.dbb-choice input[value="90"]').check();
      await section.locator(i===1?'.dbb-save-top':'.dbb-save').click();
      await section.locator('[data-open="alert"]').click();
      if(!await section.locator('.dbb-choice input[value="90"]').isChecked())throw new Error('Save failed');
      await section.locator('.dbb-choice input[value="100"]').check();
      await section.locator(i===1?'.dbb-cancel-top':'.dbb-close').click();
      await section.locator('[data-open="alert"]').click();
      if(!await section.locator('.dbb-choice input[value="90"]').isChecked())throw new Error('Cancel failed');
    }
  }
  if(errors.length)throw new Error(errors.join('\n'));
  await browser.close();
  console.log('PASS: 3 designs, 2 panel contents, 736/320px layout, save/cancel interactions, no page errors.');
})().catch(error=>{console.error(error);process.exitCode=1;});
