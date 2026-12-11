"""One-time migration and repeatable resource generation for the initial language catalog.

Run from the project root. Exact source literals are migrated only when still present.
All three translations are explicit; nothing is translated at runtime or downloaded.
"""
from pathlib import Path
import json
import re
from xml.sax.saxutils import escape

# resource key, original Simplified Chinese, English, Traditional Chinese
CATALOG = [
('app_name','电饱饱','DianBaoBao','電飽飽'),
('widget_description','约4×2格的双行充电参数。点击刷新、切换参数、一键开关电量达标提醒；提醒不会停止充电。','A compact 4×2 battery widget. Refresh readings, switch metrics and toggle charge alerts. Alerts do not stop charging.','約4×2格的雙行充電參數。點一下重新整理、切換參數、一鍵開關電量達標提醒；提醒不會停止充電。'),
('not_provided','设备未提供','Not available','裝置未提供'),
('state_full','已吃饱 · 电量充足','Fully charged','已吃飽 · 電量充足'),
('state_charging','正在充电','Charging','正在充電'),
('state_waiting','已接电 · 暂未充入','Plugged in · Not charging','已接電 · 暫未充入'),
('state_battery','电池供电中','On battery','電池供電中'),
('state_unknown','电池状态未知','Battery status unknown','電池狀態未知'),
('source_charger','充电器','Charger','充電器'),
('source_wireless','无线充电','Wireless','無線充電'),
('source_none','未接电源','Unplugged','未接電源'),
('source_external','外部电源','External','外部電源'),
('full_message','今天也电力满满','All charged up','今天也電力滿滿'),
('wait_resume','等待手机恢复充电','Waiting for charging to resume','等待手機恢復充電'),
('feed_message','等你来喂一口电','Ready for a little recharge','等你來餵一口電'),
('eta_unavailable','系统暂未提供充满预估','Charge time unavailable','系統暫未提供充滿預估'),
('health_good','系统状态正常','Normal','系統狀態正常'),
('health_hot','系统报告过热','Overheating','系統回報過熱'),
('health_cold','系统报告低温','Cold','系統回報低溫'),
('health_dead','系统报告电池异常','Battery issue','系統回報電池異常'),
('health_voltage','系统报告过压','Overvoltage','系統回報過壓'),
('health_failure','系统报告故障','Fault','系統回報故障'),
('monitor_error','监测未能启动，请打开电饱饱重试。','Monitoring could not start. Open DianBaoBao and try again.','監測未能啟動，請開啟電飽飽重試。'),
('alert_error','提醒监测未启动，请打开电饱饱重试。','Alert monitoring could not start. Open DianBaoBao and try again.','提醒監測未啟動，請開啟電飽飽重試。'),
('allow_alert_error','请允许提醒通知后重试。','Allow alert notifications and try again.','請允許提醒通知後重試。'),
('widget_full','已经充满','Full','已經充滿'),
('widget_plugged','已连接电源','Plugged in','已連接電源'),
('widget_loading','读取电池中','Reading battery','讀取電池中'),
('mode_note', '。优先显示驱动协议；读不到时按电池净功率分档。点击打开电饱饱查看依据。', '. Driver protocol first; otherwise an app-defined battery net-power band. Open DianBaoBao for details.', '。優先顯示驅動協定；讀不到時按電池淨功率分檔。點一下開啟電飽飽查看依據。'),
('battery_prefix','电量 ','Battery ','電量 '),
('unknown','未知','Unknown','未知'),
('open_suffix','，点击打开电饱饱',', tap to open DianBaoBao','，點一下開啟電飽飽'),
('metric_temp','电池温度','Temp','電池溫度'),
('metric_voltage','电池电压','Voltage','電池電壓'),
('metric_source','电源类型','Source','電源類型'),
('metric_current','净电流','Current','淨電流'),
('metric_health','系统状态','Health','系統狀態'),
('metric_power','净功率≈','Power≈','淨功率≈'),
('metric_charge','剩余电荷','Charge','剩餘電荷'),
('health_prefix','系统报告','System reports ','系統回報'),
('retry_app','请打开App重试','Open app','請開啟App重試'),
('updated_suffix','更新，',' updated, ','更新，'),
('monitor_running','持续监测中','Monitoring','持續監測中'),
('manual_mode','事件与手动刷新','Event / manual refresh','事件與手動重新整理'),
('switch_metrics','切换参数','Metrics','切換參數'),
('alert_suffix','% 提醒','% alert','% 提醒'),
('charge_alert','充电提醒','Alert','充電提醒'),
('off','关闭','Off','關閉'),
('on','开启','On','開啟'),
('alert_accessibility_suffix','%电量达标提醒；仅通知，不控制充电','% battery alert; notification only, does not control charging','%電量達標提醒；僅通知，不控制充電'),
('not_provided_short','未提供','N/A','未提供'),
('mode_slow', '慢充', 'Slow', '慢充'),
('mode_fast', '快充', 'Fast', '快充'),
('mode_super', '超级快充', 'Super fast', '超級快充'),
('mode_unknown','档位未知','Mode unknown','檔位未知'),
('protocol_prefix','协议线索：','Protocol hint: ','協定線索：'),
('protocol_unavailable','设备未开放可读的协议节点。\n普通应用不能保证读取 PD/PPS/QC/小米私有协议的完整握手结果。','No readable protocol nodes are exposed.\nAn ordinary app cannot guarantee access to the full PD/PPS/QC/Xiaomi handshake.','裝置未開放可讀取的協定節點。\n一般應用程式無法保證讀取 PD/PPS/QC/小米私有協定的完整交握結果。'),
('protocol_caution','\n仅为驱动线索，并非完整握手记录；数字快充类型需真机验证，暂不映射成快充档位。','\nDriver hints only, not a full handshake record. Numeric charge types require device validation and are not mapped to charge modes.','\n僅為驅動線索，並非完整交握紀錄；數字快充類型需實機驗證，暫不對應至快充檔位。'),
('protocol_ambiguous','未明确当前类型（保留原始值）','Active type not identified (raw value retained)','未明確指出目前類型（保留原始值）'),
('protocol_pd','USB PD（未明确 PPS）','USB PD (PPS unspecified)','USB PD（未明確指出 PPS）'),
('protocol_qc','HVDCP / QC 线索','HVDCP / QC hint','HVDCP / QC 線索'),
('protocol_qc3','HVDCP 3 / QC 3 线索','HVDCP 3 / QC 3 hint','HVDCP 3 / QC 3 線索'),
('protocol_dcp','USB DCP（不代表完整快充协议）','USB DCP (not a complete fast-charge protocol)','USB DCP（不代表完整快充協定）'),
('protocol_type_c','USB Type-C（未明确 PD/PPS）','USB Type-C (PD/PPS unspecified)','USB Type-C（未明確指出 PD/PPS）'),
('protocol_unmapped','未适配的驱动值','Unmapped driver value','尚未支援的驅動值'),
('gauge_full','电力满满','Fully charged','電力滿滿'),
('gauge_fed','今天也吃饱了','Ready to go','今天也吃飽了'),
('gauge_eta','预计充满','Time to full','預計充滿'),
('system_unavailable','系统暂未提供','Not available','系統暫未提供'),
('tagline','充电小饭堂','Charge café','充電小飯堂'),
('intro','给手机喂点电，把参数看明白。','A little recharge. A clearer picture.','給手機餵點電，把參數看明白。'),
('reading','正在读取电池…','Reading battery…','正在讀取電池…'),
('voltage','电压','Voltage','電壓'),
('current','电流','Current','電流'),
('power','功率≈','Power≈','功率≈'),
('temperature','温度','Temp','溫度'),
('power_note','净功率≈电池电压×净电流；非充电器输入功率。\n正值表示流入电池，负值表示电池供电。','Net power ≈ battery voltage × net current, not charger input power.\nPositive means power entering the battery; negative means battery use.','淨功率≈電池電壓×淨電流；非充電器輸入功率。\n正值表示流入電池，負值表示電池供電。'),
('start_monitor','开启持续监测','Start monitoring','開啟持續監測'),
('refresh_action','↻ 刷新','↻ Refresh','↻ 重新整理'),
('refresh_done','已读取最新电池数据','Battery readings updated','已讀取最新電池資料'),
('desktop_title','把电饱饱端上桌面','Bring it to your home screen','把電飽飽端上桌面'),
('desktop_intro','约4×2格，电量与参数一眼看清。\n桌面直接刷新、切换参数、开关电量提醒。','A compact 4×2 view of your battery.\nRefresh, switch metrics and toggle alerts on your home screen.','約4×2格，電量與參數一眼看清。\n桌面直接重新整理、切換參數、開關電量提醒。'),
('add_widget','＋ 添加桌面小组件','＋ Add home screen widget','＋ 新增桌面小工具'),
('energy_title','这一段，吃了多少电？','Energy sampled this session','這一段，吃了多少電？'),
('energy_note','仅累加本段监测中已采样的正向电池净能量。\n暂停、进程结束和长时间休眠的空白不补算；不是插座电量计。','Only sampled positive net battery energy is counted.\nGaps during pauses, process termination or long sleep are excluded. This is not a wall power meter.','僅累加本段監測中已取樣的正向電池淨能量。\n暫停、程序結束和長時間休眠的空白不補算；並非插座電量計。'),
('settings_title','小饭堂设置','Settings','小飯堂設定'),
('current_settings','电流读取适配','Current reading calibration','電流讀取調整'),
('charging_details_action','充电档位与协议 · 查看依据','Charging mode & protocol details','充電檔位與協定 · 查看依據'),
('diagnostic_action','手机适配信息 · 复制诊断','Device details & diagnostics','手機支援資訊 · 複製診斷'),
('help_action','小米后台设置与使用说明','Background settings & help','小米背景設定與使用說明'),
('footer','电饱饱 0.4.2  ·  本地记录  ·  无广告\n不申请联网、短信、位置或存储权限','DianBaoBao 0.5.0 · Local data · No ads\nNo internet, SMS, location or storage permissions','電飽飽 0.5.0 · 本機紀錄 · 無廣告\n不申請網路、簡訊、位置或儲存空間權限'),
('not_charging','未充电','Not charging','未充電'),
('pause_monitor','暂停持续监测','Pause monitoring','暫停持續監測'),
('update_separator',' 更新 · ',' updated · ',' 更新 · '),
('widget_monitor_active','桌面监测已开启','Widget monitoring active','桌面監測已開啟'),
('widget_manual','桌面随系统事件或手动更新','Widget updates on delivered events or taps','桌面隨系統事件或手動更新'),
('monitor_retry','监测未启动，请在此重新开启','Monitoring stopped; restart here','監測未啟動，請在此重新開啟'),
('samples_empty','开启持续监测后，开始记录这一段采样。','Start monitoring to record samples for this session.','開啟持續監測後，開始記錄這一段取樣。'),
('samples_no_power','暂无有效充电功率采样\n','No valid charging power samples yet\n','暫無有效充電功率取樣\n'),
('sample_energy_format','已采样净充入 ≈ %.3f Wh\n','Sampled net charge ≈ %.3f Wh\n','已取樣淨充入 ≈ %.3f Wh\n'),
('samples_format','%d 次读数 · %s 开始%s','%d readings · Started %s%s','%d 次讀數 · %s 開始%s'),
('paused_suffix',' · 已暂停',' · Paused',' · 已暫停'),
('alert_prefix','电量提醒：','Charge alert: ','電量提醒：'),
('enabled','已开启','Active','已開啟'),
('not_running','尚未运行','Not running','尚未執行'),
('notification_permission_title','允许电饱饱发通知','Allow DianBaoBao notifications','允許電飽飽傳送通知'),
('notification_permission_body','持续监测会显示运行状态，并在达到设定电量时提醒你。请允许通知；也可以先只用桌面手动刷新。','Monitoring shows an ongoing status and alerts you at your chosen battery level. Allow notifications, or use manual widget refresh for now.','持續監測會顯示執行狀態，並在達到設定電量時提醒你。請允許通知；也可以先只用桌面手動重新整理。'),
('continue_action','继续','Continue','繼續'),
('manual_action','先手动刷新','Use manual refresh','先手動重新整理'),
('enable_alert_title','请开启电量提醒通知','Enable charge alert notifications','請開啟電量提醒通知'),
('enable_alert_body','电量达标提醒需要允许应用通知，并开启“电量达标提醒”通知类别。','Allow app notifications and enable the Charge alerts notification category.','電量達標提醒需要允許應用程式通知，並開啟「電量達標提醒」通知類別。'),
('open_settings','打开应用设置','Open app settings','開啟應用程式設定'),
('monitor_only','关闭提醒，仅监测','Monitor without alerts','關閉提醒，僅監測'),
('cancel','取消','Cancel','取消'),
('monitor_failed_title','监测暂未启动','Monitoring did not start','監測暫未啟動'),
('monitor_failed_body','\n请检查系统对电饱饱的后台运行限制后重试。','\nCheck background restrictions for DianBaoBao and try again.','\n請檢查系統對電飽飽的背景執行限制後重試。'),
('okay','知道了','Got it','知道了'),
('manual_allowed_title','可以继续手动使用','Manual refresh is still available','可以繼續手動使用'),
('manual_allowed_body','桌面刷新和切换参数不受影响。要使用持续监测与提醒，可在系统设置中允许通知。','Widget refresh and metric switching still work. Allow notifications in system settings to use monitoring and alerts.','桌面重新整理和切換參數不受影響。若要使用持續監測與提醒，可在系統設定中允許通知。'),
('pin_manual_title','手动添加小组件','Add the widget manually','手動新增小工具'),
('pin_manual_body','长按手机桌面空白处 → 添加小组件／小部件 → 找到“电饱饱”。\n\n部分小米桌面会放在“安卓小部件”列表中。添加后可长按拖动边框调整大小。','Long-press an empty area of your home screen → Widgets → DianBaoBao.\n\nSome Xiaomi launchers list it under Android widgets. Long-press the added widget to resize it.','長按手機桌面空白處 → 新增小工具 → 找到「電飽飽」。\n\n部分小米桌面會放在「Android 小工具」清單中。新增後可長按拖動邊框調整大小。'),
('alert_80','80%：吃到八分饱','80%: A little room to spare','80%：吃到八分飽'),
('alert_90','90%：再来一小口','90%: One more little bite','90%：再來一小口'),
('alert_100','100%：电力满满','100%: All charged up','100%：電力滿滿'),
('disable_alert','关闭提醒','Turn off alerts','關閉提醒'),
('alert_settings_title','电量达标提醒（需持续监测）','Charge alerts (monitoring required)','電量達標提醒（需持續監測）'),
('calibration_intro','默认遵循安卓标准：原始值单位为 μA，正值表示流入电池。只有读数明显异常并确认设备差异时再修改。','Android defaults: raw current is in μA; positive means current entering the battery. Change these settings only after confirming a device-specific difference.','預設遵循 Android 標準：原始值單位為 μA，正值表示流入電池。僅在讀數明顯異常且確認裝置差異後修改。'),
('calibration_ma','厂商原始值实际是 mA','Device actually reports current in mA','廠商原始值實際為 mA'),
('calibration_reverse','反转电流方向','Reverse current direction','反轉電流方向'),
('save','保存','Save','儲存'),
('calibration_saved','已保存。可重新开启监测，开始新一段采样。','Saved. Restart monitoring to begin a new sampling session.','已儲存。可重新開啟監測，開始新一段取樣。'),
('calibration_reset','恢复标准','Restore defaults','恢復預設'),
('diagnostic_header','电饱饱 0.4.2 适配信息\n','DianBaoBao 0.5.0 diagnostics\n','電飽飽 0.5.0 裝置資訊\n'),
('diag_status','\n状态：','\nStatus: ','\n狀態：'),
('diag_source','\n电源：','\nSource: ','\n電源：'),
('diag_level','\n电量：','\nBattery: ','\n電量：'),
('diag_voltage','%\n电压：','%\nVoltage: ','%\n電壓：'),
('diag_raw_current','\nCURRENT_NOW 原始值：','\nRaw CURRENT_NOW: ','\nCURRENT_NOW 原始值：'),
('unsupported','不支持','Unsupported','不支援'),
('diag_current','\n换算后净电流：','\nConverted net current: ','\n換算後淨電流：'),
('diag_average','\n平均净电流：','\nAverage net current: ','\n平均淨電流：'),
('diag_power','\n估算净功率：','\nEstimated net power: ','\n估算淨功率：'),
('diag_temp','\n温度：','\nTemperature: ','\n溫度：'),
('diag_counter','\n剩余电荷计数：','\nRemaining charge counter: ','\n剩餘電荷計數：'),
('diag_capacity_note','（非设计容量）\n电池状态：',' (not design capacity)\nBattery health: ','（非設計容量）\n電池狀態：'),
('diag_ma','\n电流mA适配：','\nmA conversion enabled: ','\n電流mA調整：'),
('diag_reverse','\n方向反转：','\nDirection reversed: ','\n方向反轉：'),
('diag_monitor','\n持续监测：','\nMonitoring: ','\n持續監測：'),
('diag_eta','\n系统充满预估毫秒：','\nSystem time to full (ms): ','\n系統充滿預估毫秒：'),
('diagnostic_title','手机适配信息','Device diagnostics','手機支援資訊'),
('copy','复制信息','Copy details','複製資訊'),
('diagnostic_clip','电饱饱诊断','DianBaoBao diagnostics','電飽飽診斷'),
('copied','已复制，可粘贴给开发者检查','Copied. You can share these details with the developer.','已複製，可貼給開發者檢查'),
('cap_mode','充电档位：','Charging mode: ','充電檔位：'),
('cap_not_charging','当前未充电','Not charging','目前未充電'),
('cap_current','\n系统 max_charging_current：','\nSystem max_charging_current: ','\n系統 max_charging_current：'),
('cap_voltage','\n系统 max_charging_voltage：','\nSystem max_charging_voltage: ','\n系統 max_charging_voltage：'),
('cap_reported','\n当前系统能力线索：','\nCurrent capability hint: ','\n目前系統能力線索：'),
('cap_peak','\n连续观测本次最高能力：','\nHighest capability observed in this session: ','\n連續觀測本次最高能力：'),
('cap_note','\n（以上均不是当前输入实测功率，也不是充电器铭牌功率；-1 表示未提供。）','\nThese are neither measured input power nor the rating printed on the charger. -1 means unavailable.','\n（以上均非目前輸入實測功率，亦非充電器標示功率；-1 表示未提供。）'),
('cap_explanation', '\n\n优先显示设备驱动开放的当前协议，例如 USB PD PPS、USB PD、QC。只读驱动线索不等于完整握手认证；USB SDP/DCP/CDP/Type-C 只是端口类型，保留在详情中，不覆盖功率分档。未适配的数字类型不猜测含义，支持类型列表中只有明确标为当前项的类型才用于显示。\n\n读不到可识别协议时，使用当前电池净功率：0至10W（含10W）慢充；大于10W至25W（含25W）快充；大于25W超级快充。是本App的显示规则，不是统一行业标准，也不是充电器铭牌功率。若协议和有效净功率都不可用，显示档位未知。\n\n功率档位会随净功率变化，不反推充电器最大能力。系统上限及本次最高能力仍作为诊断信息展示，不决定无协议时的档位。\n\n自动协议读取在后台线程尝试，连续观察时最多约每15秒重新尝试一次，不会因此启动持续监测。观察到拔电、切换电源或超过90秒的观察间断后清除旧协议；未观察到的快速拔插无法可靠重建。\n\n', '\n\nDisplay the active protocol exposed by the driver first, such as USB PD PPS, USB PD or QC. Read-only driver hints are not a verified handshake. USB SDP/DCP/CDP/Type-C are port types, retained in details without overriding the power band. Unmapped numeric types are not guessed; a supported-type list is used only when an active entry is explicitly marked.\n\nWithout a recognizable protocol, use current battery net power: 0–10W inclusive is Slow; above 10W through 25W inclusive is Fast; above 25W is Super fast. These are app-defined bands, not a universal standard or the charger nameplate rating. If both protocol and valid net power are unavailable, show Mode unknown.\n\nPower bands change with net power and do not infer maximum charger capability. System limits and the highest capability hint remain diagnostic information, not the fallback display basis.\n\nAutomatic protocol reads run on a worker, at most about once per 15 seconds during continuous observation. They do not start monitoring. An observed unplug, source change or observation gap over 90 seconds clears the cache. Unobserved rapid reconnects cannot be reconstructed reliably.\n\n', '\n\n優先顯示裝置驅動開放的目前協定，例如 USB PD PPS、USB PD、QC。唯讀驅動線索不等於完整交握認證；USB SDP/DCP/CDP/Type-C 僅為連接埠類型，保留在詳情中，不覆蓋功率分檔。未適配的數字類型不猜測含義，支援類型清單中只有明確標為目前項目的類型才用於顯示。\n\n讀不到可識別協定時，使用目前電池淨功率：0至10W（含10W）慢充；大於10W至25W（含25W）快充；大於25W超級快充。是本App的顯示規則，不是統一業界標準，也不是充電器銘牌功率。若協定及有效淨功率皆不可用，顯示檔位未知。\n\n功率檔位會隨淨功率變化，不反推充電器最大能力。系統上限及本次最高能力仍作為診斷資訊顯示，不決定無協定時的檔位。\n\n自動協定讀取在背景執行緒嘗試，連續觀察時最多約每15秒重新嘗試一次，不會因此啟動持續監測。觀察到拔電、切換電源或超過90秒的觀察間斷後清除舊協定；未觀察到的快速拔插無法可靠重建。\n\n'),
('charging_details_title','充电档位与协议','Charging mode & protocol','充電檔位與協定'),
('protocol_reading','正在尝试读取系统协议线索…','Reading system protocol hints…','正在嘗試讀取系統協定線索…'),
('protocol_unplugged','未接电源，暂不读取可能残留的驱动协议值。','Unplugged. Stale driver protocol values are not read.','未接電源，暫不讀取可能殘留的驅動協定值。'),
('protocol_source_changed','电源状态已改变，请重新打开此页读取。','The power source changed. Reopen this page to read it again.','電源狀態已改變，請重新開啟此頁讀取。'),
('help_title','让小饭堂正常营业','Keep DianBaoBao running','讓小飯堂正常營業'),
('help_body','① 首次打开后，添加桌面小组件。\n\n② 未开启持续监测时，收到系统电池状态或接电、断电事件会刷新组件；系统休眠、进程结束及后台限制可能延迟或阻止事件，不能保证秒级更新。手动刷新和切换参数仍可用。开启持续监测后，亮屏约每10秒采样，熄屏会降低频率；系统休眠可能延迟更新。\n\n③ 如果小米系统暂停了监测，在应用信息中检查后台运行、电池策略及自启动设置；不同澎湃 OS 版本的名称可能不同。重启手机或强行停止后，需手动重新开启监测。\n\n④ 达标提醒不会停止充电。电池净功率是估算值；双电芯、厂商读数差异和手机自身耗电都会影响它与充电器功率的对应关系。\n\n⑤ 不支持的参数显示“设备未提供”。诊断信息只在本机展示，由你决定是否复制分享。','1. Open the app once, then add the home screen widget.\n\n2. Without monitoring, delivered battery or power connection events refresh the widget. Device sleep, process termination and background restrictions may delay or prevent events; updates within seconds are not guaranteed. Manual refresh and metric switching remain available. While monitoring, samples are taken about every 10 seconds with the screen on and less often with it off. Device sleep may delay updates.\n\n3. If monitoring stops, check background activity, battery optimization and autostart settings. Names vary across devices and Xiaomi HyperOS versions. Restart monitoring manually after a reboot or force-stop.\n\n4. Alerts do not stop charging. Battery net power is estimated. Cell configuration, vendor readings and the phone’s own consumption affect how it compares with charger power.\n\n5. Unsupported readings show “Not available” or “N/A”. Diagnostics stay on this device unless you choose to copy and share them.','① 首次開啟後，新增桌面小工具。\n\n② 未開啟持續監測時，收到系統電池狀態或接電、斷電事件會重新整理小工具；系統休眠、程序結束及背景限制可能延遲或阻止事件，無法保證秒級更新。手動重新整理與切換參數仍可用。開啟持續監測後，亮屏約每10秒取樣，熄屏會降低頻率；系統休眠可能延遲更新。\n\n③ 若監測被暫停，請在應用程式資訊中檢查背景執行、電池策略及自動啟動設定；不同手機或小米 HyperOS 版本的名稱可能不同。重新啟動手機或強制停止後，需手動重新開啟監測。\n\n④ 達標提醒不會停止充電。電池淨功率為估算值；電芯配置、廠商讀數差異和手機本身耗電，都會影響它與充電器功率的對應關係。\n\n⑤ 不支援的參數顯示「裝置未提供」或「未提供」。診斷資訊僅在本機顯示，由你決定是否複製分享。'),
('channel_monitor','持续监测状态','Monitoring status','持續監測狀態'),
('channel_monitor_description','显示当前充电参数，可随时停止','Current battery readings; monitoring can be stopped at any time','顯示目前充電參數，可隨時停止'),
('channel_alert','电量达标提醒','Charge alerts','電量達標提醒'),
('alert_notification_title','电饱饱：已达到 ','DianBaoBao: reached ','電飽飽：已達到 '),
('current_level_prefix','当前电量 ','Battery level ','目前電量 '),
('alert_notification_suffix','% · 这是提醒，手机仍自行管理充电。','% · Reminder only; your phone still manages charging.','% · 這是提醒，手機仍自行管理充電。'),
('power_unavailable','净功率暂不可用','Net power unavailable','淨功率暫不可用'),
('notification_power_format','电池净功率≈%.2f W','Battery net power ≈ %.2f W','電池淨功率≈%.2f W'),
('notification_app_prefix','电饱饱 · ','DianBaoBao · ','電飽飽 · '),
('tap_details',' · 点击查看',' · Tap for details',' · 點一下查看'),
('pause_monitor_short','暂停监测','Pause','暫停監測'),
('widget_gauge_accessibility','电量，点击打开电饱饱','Battery level; tap to open DianBaoBao','電量，點一下開啟電飽飽'),
('widget_refresh_accessibility','立即刷新充电数据','Refresh battery readings now','立即重新整理充電資料'),
('widget_switch_accessibility','切换充电参数和电池详情','Switch between charging metrics and battery details','切換充電參數和電池詳情'),
('widget_alert_accessibility','开启电量达标提醒，需要持续监测','Enable battery level alerts; monitoring required','開啟電量達標提醒，需要持續監測'),
('refresh_short','刷新数据','Refresh','重新整理'),
('refresh_hint','点击刷新','Tap refresh','點一下重新整理'),
('reading_short','正在读取','Reading','正在讀取'),
('gauge_after_add','添加后显示电量，点击打开电饱饱','Shows battery level after adding; tap to open DianBaoBao','新增後顯示電量，點一下開啟電飽飽'),
('refresh_data_hint','点击刷新读取数据','Tap refresh for readings','點一下重新整理以讀取資料'),
('battery_net_note','电池端净值 · 功率估算','Battery net values · Estimated power','電池端淨值 · 功率估算'),
('thermal_details','温度详情','Battery details','溫度詳情'),
('start_monitor_short','开启监测','Monitor','開啟監測'),
('widget_name','电饱饱 · 双行充电参数','DianBaoBao · Battery widget','電飽飽 · 雙行充電參數'),
('duration_hours_minutes','%1$d小时%2$d分钟','%1$dh %2$dm','%1$d小時%2$d分鐘'),
('duration_minutes','%1$d分钟','%1$dm','%1$d分鐘'),
('eta_format','系统预估 %s充满','System estimate: %s to full','系統預估 %s充滿'),
('cap_display_source', '\n显示依据：', '\nDisplay basis: ', '\n顯示依據：'),
('cap_source_protocol', '驱动协议线索', 'Driver protocol hint', '驅動協定線索'),
('cap_source_power', '当前电池净功率', 'Current battery net power', '目前電池淨功率'),
('done', '完成', 'Done', '完成'),
('glass_alert_hint', '到量时提醒，不会停止充电。提醒需要持续监测。', 'Get an alert at your target level. Charging continues. Monitoring is required.', '到量時提醒，不會停止充電。提醒需要持續監測。'),
('glass_unit_title', '设备原始电流单位', 'Raw device current unit', '裝置原始電流單位'),
('glass_unit_ua', 'μA · 标准', 'μA · Standard', 'μA · 標準'),
('glass_unit_ma', 'mA · 适配', 'mA · Device', 'mA · 適配'),
('glass_reverse_hint', '修正充入与放电的正负号', 'Correct the charge/discharge sign', '修正充入與放電的正負號'),
('glass_settings_short', '设置', 'Settings', '設定'),
('standby_title','横屏充电待机','Charging stand','橫向充電待機'),
('standby_service','电饱饱 · 充电屏保','DianBaoBao · Charging screensaver','電飽飽 · 充電螢幕保護'),
('standby_intro','把手机横放，留一盏安静的充电仪表。\n\n大时钟与电池参数同屏显示，支持有线和无线接电。待机显示期间约每10秒读取参数，系统事件可触发额外更新；不自动开启持续监测或累计Wh。轻触显示控制，切换表盘或夜间低亮配色；拔电后退出。\n\n这是一张低亮显示页面，不是系统硬件息屏显示。屏幕仍会耗电，内容会轻微位移以减少固定位置停留，不能保证避免烧屏。\n\n自动进入有两种方式：App前台横屏接电时进入；或在系统屏保中选择电饱饱，并设置充电时启动。系统屏保入口、触发时机与横屏支持由手机系统决定；按电源键通常不会直接启动屏保。','Place your charging phone sideways for a quiet clock and battery dashboard.\n\nWired and wireless power are supported. Readings are sampled about every 10 seconds while visible; system events may add updates. This does not start monitoring or accumulate Wh. Tap to reveal controls, change the clock or use dim night colors. Unplugging ends the session.\n\nThis is a dim display, not hardware Always On Display. The screen uses power. Small position shifts reduce static placement but cannot guarantee burn-in prevention.\n\nAuto entry works while this app is in the foreground, powered and in landscape. Alternatively, select DianBaoBao in system screensaver settings and choose charging activation. Availability, activation and orientation depend on your device. Pressing the power button usually does not start a screensaver.','將手機橫放，留一盞安靜的充電儀表。\n\n大時鐘與電池參數同屏顯示，支援有線與無線接電。顯示期間約每10秒讀取參數，系統事件可額外更新；不自動開啟持續監測或累計Wh。輕觸顯示控制，可切換錶盤或夜間低亮配色；拔電後退出。\n\n這是低亮顯示頁面，並非系統硬體息屏顯示。螢幕仍會耗電；內容輕微位移以減少固定停留，無法保證避免烙印。\n\n自動進入有兩種方式：App前景橫向接電時進入；或在系統螢幕保護設定選擇電飽飽並設定充電時啟動。入口、時機與橫向支援由系統決定；按電源鍵通常不會直接啟動。'),
('standby_enter','进入待机','Enter','進入待機'),
('standby_system','设置充电屏保','Screen saver settings','設定充電螢幕保護'),
('standby_auto','前台横屏自动进入','Auto-enter in landscape','前景橫向自動進入'),
('standby_auto_hint','开启后立即生效，仅在电饱饱前台接电时触发','Applies immediately; only while DianBaoBao is open and powered','開啟後立即生效，僅在電飽飽前景接電時觸發'),
('standby_no_settings','系统未开放屏保设置，请使用“进入待机”。','Screen saver settings are unavailable. Use Enter instead.','系統未開放螢幕保護設定，請使用「進入待機」。'),
('standby_night','夜间','Night','夜間'),
('standby_day','日间','Day','日間'),
('standby_clock','表盘','Clock','錶盤'),
('standby_exit','退出待机','Exit charging stand','退出待機'),
('standby_updated','读数更新','Readings updated','讀數更新'),
('standby_touch_hint','轻触显示控制','Tap for controls','輕觸顯示控制'),
]

ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/'app/src/main/res'
literal_pattern=re.compile(r'"(?:[^"\\]|\\.)*"')
source_map={zh:key for key,zh,en,hant in CATALOG}
assert len(source_map)==len(CATALOG),'Duplicate source text'

def android_text(value):
    value=value.replace('\\','\\\\').replace('"','\\"').replace("'","\\'").replace('\n','\\n')
    return '"'+escape(value)+'"'

for folder,index in [('values',2),('values-zh',1),('values-b+zh+Hans',1),('values-b+zh+Hant',3)]:
    target=RES/folder/'strings.xml';target.parent.mkdir(parents=True,exist_ok=True)
    lines=['<?xml version="1.0" encoding="utf-8"?>','<resources>']
    for row in CATALOG:
        value=row[index]
        value=value.replace('0.4.2','0.6.0').replace('0.5.0','0.6.0')
        lines.append(f'    <string name="{row[0]}" formatted="false">{android_text(value)}</string>')
    lines.append('</resources>')
    target.write_text('\n'.join(lines)+'\n',encoding='utf-8')

for file in (ROOT/'app/src/main/java').rglob('*.java'):
    if file.name=='ChargeMode.java':continue # pure-Java calculation model is intentionally Android-free
    text=file.read_text(encoding='utf-8')
    def replace_literal(match):
        value=json.loads(match.group())
        if value in source_map:return 'L.t(R.string.'+source_map[value]+')'
        if re.search('[\u4e00-\u9fff]',value):raise ValueError(f'Untranslated Java: {file.name}: {value!r}')
        return match.group()
    text=literal_pattern.sub(replace_literal,text).replace('Locale.CHINA','L.locale()')
    file.write_text(text,encoding='utf-8')

for file in list((RES/'layout').glob('*.xml'))+[ROOT/'app/src/main/AndroidManifest.xml']:
    text=file.read_text(encoding='utf-8')
    def replace_attribute(match):
        value=match.group(2)
        if value in source_map:return match.group(1)+'"@string/'+source_map[value]+'"'
        if re.search('[\u4e00-\u9fff]',value):raise ValueError(f'Untranslated XML: {file.name}: {value!r}')
        return match.group()
    text=re.sub(r'(android:(?:text|contentDescription|label)=)"([^"]*)"',replace_attribute,text)
    file.write_text(text,encoding='utf-8')
print(f'Generated {len(CATALOG)} strings in English, Simplified and Traditional Chinese; migrated remaining literals.')
