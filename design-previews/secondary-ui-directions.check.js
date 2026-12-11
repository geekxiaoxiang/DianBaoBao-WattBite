
    (()=>{
      const root=document.getElementById('dbb-secondary-directions');
      const template=root.querySelector('#dbb-phone-template');
      const selector=root.querySelector('#dbb-scene-choice');
      const views=[];
      let scene='alert';
      function remember(){
        const values=Object.fromEntries(views.map(v=>[v.look,{target:v.target,unit:v.unit,reverse:v.reverse}]));
        if(window.openai?.setWidgetState)window.openai.setWidgetState({modelContent:{preview:'电饱饱二级界面方向',scene},privateContent:{scene,values}}).catch(()=>{});
      }
      function render(v){
        v.phone.style.setProperty('--dbb-radius',v.radius+'px');
        v.phone.style.setProperty('--dbb-dim',String(v.dim));
        v.panel.hidden=!v.open;v.shade.hidden=!v.open;
        v.panel.setAttribute('aria-label',scene==='alert'?'充电提醒设置':'电流读取适配设置');
        v.phone.querySelector('.dbb-panel-title').textContent=scene==='alert'?'充电提醒':'读数适配';
        v.phone.querySelector('.dbb-subtitle').textContent=scene==='alert'?'给手机留一点刚刚好的饱。':'让读数和你的手机对上号。';
        v.phone.querySelectorAll('[data-content]').forEach(el=>el.hidden=el.dataset.content!==scene);
        v.phone.querySelector('.dbb-save').textContent=scene==='alert'?'保存提醒':'保存设置';
        v.phone.querySelectorAll('.dbb-choice input').forEach(el=>el.checked=el.value===v.target);
        v.phone.querySelectorAll('[data-unit]').forEach(el=>el.checked=el.value===v.unit);
        v.phone.querySelector('.dbb-switch').checked=v.reverse;
      }
      function close(v,save){
        v.open=false;render(v);
        if(save){v.toast.textContent='已保存 · 交互示意';v.toast.hidden=false;clearTimeout(v.timer);v.timer=setTimeout(()=>v.toast.hidden=true,1800);}
        remember();
      }
      root.querySelectorAll('[data-stage]').forEach(stage=>{
        const phone=template.content.firstElementChild.cloneNode(true);stage.append(phone);
        const look=stage.dataset.stage;phone.dataset.look=look;
        const v={look,phone,panel:phone.querySelector('.dbb-panel'),shade:phone.querySelector('.dbb-shade'),toast:phone.querySelector('.dbb-toast'),target:'80',unit:'ua',reverse:true,open:true,radius:look==='console'?20:30,dim:.56,timer:null,saved:{target:'80',unit:'ua',reverse:true}};
        phone.querySelectorAll('.dbb-choice input').forEach(input=>{input.name='dbb-alert-'+look;input.addEventListener('change',()=>{v.target=input.value;render(v);remember();});});
        phone.querySelectorAll('[data-unit]').forEach(input=>{input.name='dbb-unit-'+look;input.addEventListener('change',()=>{v.unit=input.value;render(v);remember();});});
        phone.querySelector('.dbb-switch').addEventListener('change',e=>{v.reverse=e.target.checked;remember();});
        phone.querySelector('.dbb-reset').addEventListener('click',()=>{v.unit='ua';v.reverse=false;render(v);remember();});
        phone.querySelectorAll('.dbb-close,.dbb-cancel-top,.dbb-shade').forEach(button=>button.addEventListener('click',()=>close(v,false)));
        phone.querySelectorAll('.dbb-save,.dbb-save-top').forEach(button=>button.addEventListener('click',()=>close(v,true)));
        phone.querySelectorAll('[data-open]').forEach(button=>button.addEventListener('click',()=>{scene=button.dataset.open;selector.value=scene;views.forEach(other=>{other.open=true;render(other);});remember();}));
        views.push(v);render(v);
        if(globalThis.Tweak){const tweak=new Tweak({container:v.panel,onChange:()=>render(v)});tweak.addSlider(v,'radius',{label:'面板圆角',min:12,max:36,step:2,unit:'px'});tweak.addSlider(v,'dim',{label:'背景遮罩',min:.3,max:.75,step:.05});}
      });
      function restore(snapshot){const saved=snapshot?.privateContent;if(!saved)return;if(['alert','adapter'].includes(saved.scene))scene=saved.scene;selector.value=scene;views.forEach(v=>{const item=saved.values?.[v.look];if(item){if(['80','90','100','off'].includes(item.target))v.target=item.target;if(['ua','ma'].includes(item.unit))v.unit=item.unit;if(typeof item.reverse==='boolean')v.reverse=item.reverse;}render(v);});}
      restore(window.openai?.widgetState);
      selector.addEventListener('change',()=>{scene=selector.value;views.forEach(v=>{v.open=true;v.toast.hidden=true;render(v);});remember();});
      window.addEventListener('openai:set_globals',e=>{if(e.detail?.globals?.widgetState)restore(e.detail.globals.widgetState);});
      if(globalThis.lucide)lucide.createIcons({attrs:{width:17,height:17}});
    })();
  