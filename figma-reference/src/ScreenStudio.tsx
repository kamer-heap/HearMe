import {useEffect, useRef, useState, type ReactNode} from 'react'
import {Icon, Pattern, fullScreenFills, severity, type Mode} from './App'

const modes=['Home','Road','Class','Hospital']
const sounds=['Doorbell','Door knock','Fire / smoke alarm','Glass breaking','Baby crying','Phone ringing','Alarm clock / beeping','Car horn','Siren','Running water']
const soundIcons=['bell','home','fire','sos','sound','bell','history','sound','bolt','sliders']
const levels=[1,2,0,1,1,2,2,4,1,4]
const groups = [
  {name:'A. Start & Home',icon:'home',rationale:'Visibility of system status · Error recovery · Shortcuts · Recognition over recall',frames:[
    ['onboarding','Onboarding / Welcome'],['microphone','Onboarding / Microphone'],['permissions','Onboarding / Notifications & battery'],['location','Onboarding / Optional location'],['intro-test','Onboarding / Test an alert'],
    ['home','Home / Listening'],['starting','Home / Starting'],['paused','Home / Paused'],['off','Home / Off'],['empty-alerts','Home / No alerts yet'],['mic-busy','Home / Mic busy'],['mic-off','Home / Mic permission off'],['model','Home / Model missing'],
  ]},
  {name:'B. Sounds',icon:'sound',rationale:'Error prevention · User control · Flexibility · Consistency · Feedback',frames:[
    ['sounds','Sounds / Home mode'],['road','Sounds / Road mode'],['detail','Sound detail / Doorbell'],['fire-off','Sound detail / Fire alarm off'],['muted','Sound detail / Muted'],
    ['check','Sound check / Best match'],['check-wait','Sound check / Waiting'],['check-none','Sound check / No supported sound'],['check-close','Sound check / Too close to call'],['check-off','Sound check / Listening off'],
    ['add-name','Add my sound / Name'],['add-record','Add my sound / Record'],['add-alert','Add my sound / Alert'],['add-test','Add my sound / Test'],['add-testing','Add my sound / Testing'],['add-pass','Add my sound / Detected'],['add-miss','Add my sound / Not detected'],['add-silent','Add my sound / Mostly silence'],['add-fail','Add my sound / Recording failed'],['add-saved','Add my sound / Saved'],
  ]},
  {name:'C. Talk',icon:'talk',rationale:'Visibility · Feedback · Error recovery · Match with the real world · Flexibility',frames:[
    ['listen','Talk / Listen'],['caption-start','Captions / Starting'],['caption-wait','Captions / Waiting'],['caption-hear','Captions / Hearing speech'],['conversation','Captions / Conversation'],['caption-net','Captions / No internet'],['caption-lang','Captions / Language unavailable'],['caption-busy','Captions / Mic busy'],['caption-service','Captions / No speech service'],
    ['type','Talk / Type'],['speaking','Type / Speaking'],['voice-wait','Type / Voice getting ready'],['volume','Type / Media volume off'],['urdu-voice','Type / Urdu voice missing'],['engine','Type / No engine'],['show-card','Type / Show card'],
  ]},
  {name:'D. Settings & subscreens',icon:'settings',rationale:'Consistency · Recoverability · Minimalist design · Help in context · Privacy trust',frames:[
    ['settings','Settings / Light'],['settings-dark','Settings / Dark'],['settings-hc','Settings / High contrast'],['online','Settings / Online captions consent'],['delete-data','Settings / Delete all data'],
    ['contacts','Emergency / Contacts'],['contacts-empty','Emergency / No contacts'],['contact-add','Emergency / Add contact'],['contact-invalid','Emergency / Invalid contact'],['contact-remove','Emergency / Remove Ali'],['contact-location','Emergency / Location'],['sos','Emergency / SOS handoff'],
    ['history','History / All'],['history-empty','History / Empty'],['history-deleted','History / Deleted with Undo'],['delete-history','History / Delete all'],['test-alerts','Settings / Test my alerts'],['help','Help / Quick answers'],['battery','Settings / Keep HearMe running'],
  ]},
  {name:'E. Alerts',icon:'bell',rationale:'Visibility · Strong feedback · User control and freedom · Minimal cognitive load',frames:[
    ['critical','Alert / Critical'],['critical-low','Alert / Critical low confidence'],['high','Alert / High · locked phone'],['medium','Alert / Medium banner'],['test','Alert / Test'],['ongoing','System / Ongoing notification'],['problem','System / Problem notification'],['locked','System / Lock-screen alert'],['tile-on','Quick Settings / On'],['tile-off','Quick Settings / Off'],['tile-paused','Quick Settings / Paused'],['toast-muted','Feedback / Muted'],['toast-wrong','Feedback / Wrong alert'],
  ]},
]
const compact=groups.flatMap(g=>g.frames)
const medium=[['home','Home / Medium'],['sounds','Sounds / Medium · two panes'],['listen','Talk / Medium'],['settings','Settings / Medium']]
const rtl=[['home','Home / Urdu RTL'],['sounds','Sounds / Urdu RTL'],['listen','Talk / Urdu RTL']]
const flows=[
  ['F1','First run',[[['onboarding','Welcome'],['microphone','Microphone'],['permissions','Notifications'],['location','Location'],['home','Home']]]],
  ['F2','Main navigation',[[['home','Home'],['sounds','Sounds'],['listen','Talk'],['settings','Settings'],['home','Home']]]],
  ['F3','Home',[[['home','Status switch'],['off','Off'],['starting','Starting'],['home','Listening']],[['home','Pause 1 hour'],['paused','Resume now'],['home','Listening']],[['mic-busy','Restart'],['home','Listening']],[['mic-off','Open settings'],['settings','Settings']],[['home','See all'],['history','History']],[['home','Start talking / Type to speak'],['listen','Listen'],['type','Type']],[['home','Send SOS'],['contacts','Emergency contacts']]]],
  ['F4','Sounds',[[['sounds','Sound row'],['detail','Severity / Feel this alert'],['sounds','Close']],[['sounds','Sound check'],['check','Best match']],[['sounds','Add my own sound'],['add-name','Name'],['add-record','Record'],['add-alert','Alert'],['add-test','Test'],['add-pass','Save'],['add-saved','Done'],['sounds','Sounds']]]],
  ['F5','Talk',[[['listen','Start captions'],['caption-wait','Listening'],['conversation','Stop captions'],['listen','Listen']],[['type','Speak / Quick phrases'],['speaking','Speaking'],['type','Show card'],['show-card','Back'],['type','Type']]]],
  ['F6','Alert',[[['locked','Lock-screen alert'],['critical','I am aware'],['home','Home']],[['critical','Mute'],['toast-muted','Undo'],['home','Home']],[['critical','Wrong alert?'],['toast-wrong','Feedback']],[['critical','Send SOS to family'],['contacts','Emergency contacts']],[['high','High'],['home','Home']],[['medium','Medium'],['home','Home']],[['test','Test'],['test-alerts','Test my alerts']]]],
  ['F7','Settings',[[['settings','Emergency'],['contacts','Contacts'],['contact-remove','Cancel / Remove']],[['settings','History'],['history','Swipe-delete'],['history-deleted','Undo']],[['settings','Sound detection'],['test-alerts','Test my alerts']],[['settings','Help and about'],['help','FAQ / Safety']],[['settings','Language and reading'],['settings','English / اردو']],[['settings','Online captions'],['online','Cancel / Yes, turn on']],[['settings','Delete all my data'],['delete-data','Cancel / Delete everything']]]],
] as const
const frameFlow=(id:string)=>onboarding.includes(id)||id==='intro-test'?0:groups[0].frames.some(([x])=>x===id)?2:groups[1].frames.some(([x])=>x===id)?3:groups[2].frames.some(([x])=>x===id)?4:groups[4].frames.some(([x])=>x===id)?5:6
function named(id:string){const flow=flows[frameFlow(id)];return `${flow[0]} ${flow[1]} / ${compact.find(([x])=>x===id)?.[1]??`${id} / Default`}`}
const heuristics=['Visibility of system status','Match between system and the real world','User control and freedom','Consistency and standards','Error prevention','Recognition rather than recall','Flexibility and efficiency of use','Aesthetic and minimalist design','Help users recognize, diagnose, and recover from errors','Help and documentation']
const titleClass='text-2xl font-bold leading-snug'
const labelClass='text-sm font-bold'
const bodyCard='min-w-0 rounded-2xl border border-(--hm-card-outline) bg-(--hm-surface) p-4'
const field='block min-h-12 w-full min-w-0 rounded-xl border border-(--hm-outline) bg-(--hm-surface) px-3 py-2 text-base text-(--hm-on-surface) placeholder:text-(--hm-on-surface)'
const batteryHint='Some phones stop apps to save battery. Allow HearMe to keep running.'
const sosHint='These people get your SOS message. HearMe opens your messages app; you always tap Send yourself.'
const mutedText='Muted for 1 hour. You can undo this on the Sounds screen.'
const wrongText='Thank you. Marked as wrong...'
const offlineText='Sound alerts are paused while captions use the microphone. They restart when you stop captions.'
const urdu:Record<string,string>={
  Home:'ہوم',Road:'سڑک',Class:'کلاس',Hospital:'ہسپتال',Sounds:'آوازیں',Talk:'گفتگو',Settings:'ترتیبات',Back:'واپس',Close:'بند کریں','Listening for sounds':'آوازیں سنی جا رہی ہیں','Listening is off':'آوازیں سننا بند ہے','Preparing sound detection...':'آوازیں پہچاننے کی تیاری ہو رہی ہے۔','Where are you?':'آپ کہاں ہیں؟','Pause 1 hour':'۱ گھنٹے کے لیے روکیں','Recent alerts':'حالیہ انتباہات','See all':'سب دیکھیں','Talk to someone':'کسی سے بات کریں','Start talking':'بات شروع کریں','Type to speak':'بولنے کے لیے لکھیں','Send SOS':'ہنگامی پیغام بھیجیں','HearMe works even when the screen is off. Tap the switch to stop.':'اسکرین بند ہونے پر بھی ہیئر می کام کرتا ہے۔ روکنے کے لیے سوئچ دبائیں۔','Microphone level (moves when there is sound)':'مائیکروفون کی سطح (آواز آنے پر بدلتی ہے)','Resume now':'ابھی دوبارہ شروع کریں',
  'Choose a mode to change its alerts:':'انتباہات بدلنے کے لیے کوئی موڈ منتخب کریں:','This is the mode you are using now.':'یہ وہ موڈ ہے جو ابھی استعمال ہو رہا ہے۔','Doorbell, baby crying and alarms alert you strongly.':'دروازے کی گھنٹی، بچے کے رونے اور الارم پر نمایاں انتباہ ملتا ہے۔','Add my own sound':'اپنی آواز شامل کریں','Sound check':'آواز کی جانچ','Select a sound to change its alerts.':'انتباہات بدلنے کے لیے آواز منتخب کریں۔',Critical:'انتہائی اہم',High:'زیادہ اہم',Medium:'درمیانہ',Low:'کم اہم',Off:'بند',
  Listen:'سنیں',Type:'لکھیں','Start captions':'گفتگو کے الفاظ دکھائیں','Stop captions':'الفاظ دکھانا بند کریں','Tap Start captions, then put the phone between you and the other person. Their words appear here.':'گفتگو کے الفاظ دکھانے کا بٹن دبائیں، پھر فون اپنے اور دوسرے شخص کے درمیان رکھیں۔ ان کے الفاظ یہاں نظر آئیں گے۔','Starting the microphone...':'مائیکروفون شروع ہو رہا ہے۔','Listening - waiting for speech':'سن رہے ہیں — بولنے کا انتظار ہے','Hearing speech...':'گفتگو سنائی دے رہی ہے۔','Other person':'دوسرا شخص',Me:'میں','Bigger caption text':'گفتگو کے بڑے حروف','Smaller caption text':'گفتگو کے چھوٹے حروف','Clear conversation':'گفتگو صاف کریں','Underlined = HearMe is not sure. Ask them to repeat.':'لکیر والے الفاظ کی پہچان میں شک ہے۔ دوبارہ کہنے کو کہیں۔',[offlineText]:'گفتگو کے الفاظ دکھاتے وقت آوازوں کے انتباہات رکے رہتے ہیں۔ الفاظ دکھانا بند کریں تو انتباہات دوبارہ شروع ہو جائیں گے۔','Type to speak...':'بولنے کے لیے لکھیں…',Speak:'بولیں','Quick phrases':'فوری جملے','Tap a phrase to speak it at once.':'جملے کو فوراً سنانے کے لیے اسے دبائیں۔','Save as quick phrase':'فوری جملے کے طور پر محفوظ کریں','Recently said':'حال ہی میں کہے گئے جملے','Show card':'کارڈ دکھائیں','Turn around':'کارڈ گھمائیں','Deleted':'حذف ہو گیا','Undo':'واپس لائیں',
}
const urSounds=['دروازے کی گھنٹی','دروازے پر دستک','آگ یا دھویں کا الارم','شیشہ ٹوٹنا','بچے کا رونا','فون کی گھنٹی','الارم گھڑی یا بیپ','گاڑی کا ہارن','سائرن','بہتا پانی']
function Btn({children,onClick,kind='outline',icon,pressed,disabled=false}:{children:ReactNode;onClick?:()=>void;kind?:'outline'|'primary'|'tonal'|'plain'|'danger';icon?:string;pressed?:boolean;disabled?:boolean}) {
  const styles={outline:'border-(--hm-outline)',primary:'border-transparent bg-(--hm-primary) text-(--hm-on-primary)',tonal:'border-transparent bg-(--hm-primary-container)',plain:'border-transparent',danger:'border-transparent bg-[#93000A] text-white'}
  return <button type="button" disabled={disabled} aria-pressed={pressed} onClick={onClick} className={`inline-flex min-h-12 min-w-12 max-w-full items-center justify-center gap-2 rounded-full border px-3 py-2 text-center text-sm font-bold leading-snug transition-[background-color,transform] active:scale-[.97] disabled:border-dashed disabled:cursor-not-allowed ${styles[kind]} [overflow-wrap:anywhere]`}>{icon&&<Icon name={icon} size={18} className={icon==='back'||icon==='chevron'?'rtl:rotate-180':''}/>}<span>{children}</span></button>
}
function Card({children,label,tonal=false}:{children:ReactNode;label?:string;tonal?:boolean}) {return <section aria-label={label} className={`${bodyCard} grid gap-3 ${tonal?'bg-(--hm-primary-container)!':''}`}>{children}</section>}
function Toggle({label,on,change}:{label:string;on:boolean;change:()=>void}) {return <button role="switch" type="button" aria-checked={on} onClick={change} className="flex min-h-12 w-full items-center justify-between gap-2 rounded-lg text-start font-bold"><span>{label}</span><span className={`relative h-8 w-14 shrink-0 rounded-full border-2 border-(--hm-outline) ${on?'bg-(--hm-primary)':'bg-(--hm-surface)'}`}><span className={`absolute inset-y-1/2 start-1 block size-5 -translate-y-1/2 rounded-full transition-transform ${on?'translate-x-6 bg-(--hm-on-primary) rtl:-translate-x-6':'bg-(--hm-on-surface)'}`}/></span></button>}
function Meter({label,active,hint}:{label:string;active:boolean;hint?:string}) {
  const [tick,setTick]=useState(0)
  useEffect(()=>{if(!active||window.matchMedia('(prefers-reduced-motion: reduce)').matches)return;const id=window.setInterval(()=>setTick(n=>(n+1)%5),850);return()=>clearInterval(id)},[active])
  const level=active?[12,9,14,10,13][tick]:0
  return <div className="grid gap-2"><p className={labelClass}>{label}</p><div role="meter" aria-label={label} aria-valuemin={0} aria-valuemax={18} aria-valuenow={level} className="grid grid-cols-[repeat(18,minmax(0,1fr))] gap-0.5">{Array.from({length:18},(_,i)=><i key={i} className={`h-3 rounded-sm transition-colors ${i<level?'bg-(--hm-primary)':'bg-(--hm-primary-container)'}`}/>)}</div>{hint&&<p className="text-sm">{hint}</p>}</div>
}
function Pill({index,text}:{index:number;text?:string}) {const item=severity[index];return <span className="inline-flex w-fit max-w-full items-center gap-1.5 rounded-full border border-(--hm-card-outline) bg-(--hm-surface) px-2 py-1 text-sm font-bold" style={{color:index===4?'var(--hm-on-surface)':`var(--hm-${item.name.toLowerCase()})`}}><Icon name={item.icon} size={16}/>{text??item.name}</span>}
function Notice({text,action,fix,warning=false}:{text:string;action?:string;fix?:()=>void;warning?:boolean}) {return <Card label={warning?'Warning banner':'Information banner'}><p className="flex items-start gap-2"><Icon name={warning?'sos':'info'}/><span>{text}</span></p>{action&&<Btn onClick={fix} kind="primary">{action}</Btn>}</Card>}
function Overlay({title,children,close,sheet=false}:{title:string;children:ReactNode;close:()=>void;sheet?:boolean}) {
  const ref=useRef<HTMLDialogElement>(null)
  useEffect(()=>{const node=ref.current;if(node&&!node.open){node.showModal();if(sheet&&!matchMedia('(prefers-reduced-motion: reduce)').matches)node.animate([{transform:'translateY(100%)'},{transform:'translateY(0)'}],{duration:220,easing:'ease-out'})}return()=>{if(node?.open)node.close()}},[sheet])
  return <dialog ref={ref} aria-label={title} onCancel={e=>{e.preventDefault();close()}} className={`fixed inset-x-0 w-[360px] max-w-[calc(100%-2rem)] max-h-[85dvh] overflow-auto border border-(--hm-outline) bg-(--hm-surface) p-4 text-(--hm-on-surface) backdrop:bg-black/65 ${sheet?'bottom-0 mx-auto mt-auto rounded-t-3xl':'m-auto rounded-3xl'}`}><h3 className={`${titleClass} mb-4`}>{title}</h3><div className="grid gap-3">{children}</div></dialog>
}

type HistoryItem={id:number;title:string;kind:'Alerts'|'Conversations';time:string}
const historySeed:HistoryItem[]=[{id:1,title:'Doorbell',kind:'Alerts',time:'Just now'},{id:2,title:'Siren',kind:'Alerts',time:'20 min ago'},{id:3,title:'Baby crying',kind:'Alerts',time:'45 min ago'},{id:4,title:'Conversation',kind:'Conversations',time:'Today'}]
const contactSeed=[{name:'Ali',phone:'0300 123 4567'},{name:'Sara',phone:'0301 234 5678'}]
const onboarding=['onboarding','microphone','permissions','location']
const errors:Record<string,[string,string,string]>={
  'mic-busy':['Another app is using the microphone. Close it, then tap Restart.','Restart','starting'],
  'mic-off':['Microphone permission is off, so HearMe cannot listen.','Open settings','settings'],
  model:['The sound detection model is missing, so HearMe cannot listen.','Get sound model','starting'],
  'caption-net':['There is no internet connection, so online captions cannot start.','Try again','caption-start'],
  'caption-lang':['Captions are not available in this language.','Change language','settings'],
  'caption-busy':['Another app is using the microphone. Close it, then tap Restart.','Restart','caption-start'],
  'caption-service':['The speech service is missing, so captions cannot start.','Open settings','settings'],
  volume:['Media volume is off, so other people will not hear the spoken words.','Turn volume up','type'],
  'urdu-voice':['The Urdu voice is not installed...','Install voice','type'],
  engine:['There is no speech engine, so HearMe cannot speak the words.','Open settings','settings'],
}
const defaultPrefs:Record<string,boolean>={Vibration:true,'Camera light flash':false,'Allow full-screen alerts':true,'Hear distant sounds better':false,'Online captions':false}

function Preview({initial,wide=false,rtlMode:initialRtl=false,mode,setMode,onScene}:{initial:string;wide?:boolean;rtlMode?:boolean;mode:Mode;setMode:(m:Mode)=>void;onScene:(s:string)=>void}) {
  const [scene,setScene]=useState(initial)
  const [currentMode,setCurrentMode]=useState('Home')
  const [editMode,setEditMode]=useState(initial==='road'?'Road':'Home')
  const [config,setConfig]=useState<Record<string,number[]>>({})
  const [sound,setSound]=useState(initial==='fire-off'?2:0)
  const [mutes,setMutes]=useState<Record<string,number>>(initial==='muted'?{'Home/0':Infinity}:{})
  const [sensitivity,setSensitivity]=useState<Record<string,number>>({})
  const [live,setLive]=useState(!['off','check-off','tile-off'].includes(initial))
  const [pause,setPause]=useState<number|null>(null)
  const [overlay,setOverlay]=useState('')
  const [toast,setToast]=useState<{text:string;undo?:()=>void}|null>(null)
  const [history,setHistory]=useState(initial==='history-empty'?[]:initial==='history-deleted'?historySeed.slice(1):historySeed)
  const [historyFilter,setHistoryFilter]=useState('All')
  const [query,setQuery]=useState('')
  const [contacts,setContacts]=useState(initial==='contacts-empty'?[]:contactSeed)
  const [contactName,setContactName]=useState('')
  const [phone,setPhone]=useState('')
  const [validation,setValidation]=useState(initial==='contact-invalid')
  const [removeName,setRemoveName]=useState('Ali')
  const [captionSize,setCaptionSize]=useState(16)
  const [captions,setCaptions]=useState(true)
  const [type,setType]=useState(initial==='show-card'?'Can you help me, please?':'')
  const [speed,setSpeed]=useState(1)
  const [phrases,setPhrases]=useState(initialRtl?['براہِ کرم آہستہ بولیں۔','کیا آپ میری مدد کر سکتے ہیں؟']:['Please speak slowly.','Can you help me?','Thank you.'])
  const [said,setSaid]=useState<string[]>([])
  const [flip,setFlip]=useState(false)
  const [word,setWord]=useState(initial.startsWith('add-')&&initial!=='add-name'?'Cooker whistle':'')
  const [clips,setClips]=useState(initial==='add-record'?2:initial.startsWith('add-')&&initial!=='add-name'?3:0)
  const [record,setRecord]=useState(false)
  const [customLevel,setCustomLevel]=useState(2)
  const [customSounds,setCustomSounds]=useState<string[]>([])
  const [prefs,setPrefs]=useState(defaultPrefs)
  const [language,setLanguage]=useState('English')
  const [colour,setColour]=useState(initial==='settings-dark'?'Dark':initial==='settings-hc'?'High contrast (outdoors)':mode==='High-contrast-outdoors'?'High contrast (outdoors)':mode)
  const [retention,setRetention]=useState('Never')
  const [textScale,setTextScale]=useState(1)
  const [testLevel,setTestLevel]=useState(0)
  const [testReturn,setTestReturn]=useState('test-alerts')
  const [perms,setPerms]=useState<Record<string,boolean>>({})
  const scroll=useRef<HTMLDivElement>(null)
  const trail=useRef<string[]>([])
  const motion=useRef<'push'|'back'|'dissolve'|'instant'>('instant')
  const interacted=useRef(false)
  const gesture=useRef<{id:number;x:number;y:number}|null>(null)
  const rtlMode=initialRtl||language==='اردو'
  const t=(s:string)=>rtlMode?urdu[s]??s:s
  const soundName=(i:number)=>i>=sounds.length?(customSounds[i-sounds.length]??word)||'Cooker whistle':rtlMode?urSounds[i]:sounds[i]
  function go(s:string,transition:'push'|'back'|'dissolve'|'instant'='push',track=true){
    if(s!==scene&&track)trail.current.push(scene)
    motion.current=s==='off'&&transition==='push'?'instant':transition;interacted.current=true;setScene(s);setOverlay('');if(!['history','sounds','home','listen','type'].includes(s))setToast(null);onScene(s);scroll.current?.scrollTo(0,0)
  }
  useEffect(()=>{
    const kind=motion.current;motion.current='instant'
    if(kind==='instant'||matchMedia('(prefers-reduced-motion: reduce)').matches)return
    const offset=(kind==='back'?-1:1)*(rtlMode?-1:1)
    const animation=scroll.current?.animate(kind==='dissolve'?[{opacity:0},{opacity:1}]:[{transform:`translateX(${offset*100}%)`},{transform:'translateX(0)'}],{duration:kind==='dissolve'?160:220,easing:'ease-out'})
    return()=>animation?.cancel()
  },[scene,rtlMode])
  function notify(text:string,undo?:()=>void){setToast({text,undo})}
  const levelOf=(i:number,m=editMode)=>config[m]?.[i]??(scene==='fire-off'&&i===2?4:levels[i]??customLevel)
  const setLevel=(i:number,l:number)=>setConfig(c=>({...c,[editMode]:Object.assign([],[...sounds,...customSounds].map((_,j)=>c[editMode]?.[j]??(scene==='fire-off'&&j===2?4:levels[j]??customLevel)),{[i]:l})}))
  const keyFor=(i:number,m=editMode)=>`${m}/${i}`
  const until=(timestamp:number)=>timestamp===Infinity?'3:40 PM':new Intl.DateTimeFormat('en-US',{hour:'numeric',minute:'2-digit'}).format(timestamp)
  const muted=(i:number,m=editMode)=>(mutes[keyFor(i,m)]??0)>Date.now()
  const timeOf=(i:number)=>until(mutes[keyFor(i)]??Infinity)
  function mute(i:number,m=editMode){const k=keyFor(i,m);setMutes(o=>({...o,[k]:Date.now()+3600000}));notify(mutedText,()=>setMutes(o=>({...o,[k]:0})))}
  const listen=()=>{setLive(true);setPause(null);go('starting','instant',false)}
  const pauseHour=()=>{setPause(Date.now()+3600000);go('paused','instant',false)}
  const changeMode=(m:string)=>{setCurrentMode(m);setEditMode(m)}
  function del(id:number){const old=history;setHistory(h=>h.filter(x=>x.id!==id));notify('Deleted',()=>setHistory(old))}
  function say(phrase:string){if(!phrase.trim())return;setType(phrase);setSaid(s=>[phrase,...s.filter(p=>p!==phrase)].slice(0,5));go('speaking','instant',false)}
  const timed:Record<string,[number,string]>={starting:[950,'home'],'caption-start':[900,'caption-wait'],'caption-wait':[1600,'caption-hear'],'caption-hear':[1100,'conversation'],'voice-wait':[850,'speaking'],speaking:[1500,'type'],'add-testing':[8000,clips>=3?'add-pass':'add-miss'],'check-wait':[1000,'check'],medium:[10000,'home']}
  useEffect(()=>{const timer=timed[scene];if(!timer||(!interacted.current&&scene!=='medium'))return;const id=window.setTimeout(()=>go(timer[1],'instant',false),timer[0]);return()=>clearTimeout(id)},[scene,initial])
  useEffect(()=>{if(!record)return;const id=window.setTimeout(()=>{setClips(n=>n+1);setRecord(false)},3000);return()=>clearTimeout(id)},[record])
  useEffect(()=>{if(!pause)return;const id=window.setTimeout(()=>{setPause(null);setScene(s=>s==='paused'?'home':s)},Math.max(0,pause-Date.now()));return()=>clearTimeout(id)},[pause])
  const chipRow=(selected:string,change:(m:string)=>void,options=modes)=><div role="group" aria-label={t('Where are you?')} className="flex flex-wrap gap-2">{options.map(m=><Btn key={m} pressed={selected===m} kind={selected===m?'primary':'outline'} onClick={()=>change(m)}>{t(m)}</Btn>)}</div>
  const levelRow=(index:number,change:(l:number)=>void)=><div role="group" aria-label="Severity Selector" className="flex flex-wrap gap-2">{severity.map((s,i)=><Btn key={s.name} pressed={index===i} kind={index===i?'primary':'outline'} icon={s.icon} onClick={()=>change(i)}>{t(s.name)}</Btn>)}</div>
  function feel(i:number){notify(`Feels like: ${severity[i].detail}`)}
  const introStep=onboarding.indexOf(scene)
  const isHome=groups[0].frames.slice(5).some(([id])=>id===scene)
  const isSoundList=['sounds','road','detail','fire-off','muted'].includes(scene)
  const isCaption=scene==='listen'||scene==='conversation'||scene.startsWith('caption-')
  const isType=['type','speaking','voice-wait','volume','urdu-voice','engine'].includes(scene)
  const isSettings=['settings','settings-dark','settings-hc','online','delete-data'].includes(scene)
  const navTarget=isHome?'Home':isSoundList?'Sounds':isCaption||isType?'Talk':isSettings?'Settings':''
  const full=['critical','critical-low','high','test'].includes(scene)
  const system=scene.startsWith('tile-')||['ongoing','problem','locked'].includes(scene)
  const localScene=compact.find(([id])=>id===scene)?.[1]??scene
  const isDetail=['detail','fire-off','muted'].includes(scene)
  const meterLabel=t('Microphone level (moves when there is sound)')
  const goNav=(nav:string)=>{if(nav!==navTarget)go(nav==='Home'?(!live?'off':pause?'paused':'home'):nav==='Sounds'?'sounds':nav==='Talk'?'listen':'settings','dissolve')}
  const title=isHome||introStep>=0||scene==='intro-test'?'HearMe':isSoundList?t('Sounds'):isCaption||isType?t('Talk'):isSettings?t('Settings'):localScene.split(' / ')[0]
  let body:ReactNode
  let modal:ReactNode
  let footer:ReactNode
  const gap='grid gap-4'
  const detail=<div className={gap}>
    <p className="font-bold">{rtlMode?'اس موڈ میں ہیئر می آپ کو کیسے خبردار کرے؟':`How should HearMe alert you in ${editMode} mode?`}</p>
    {levelRow(levelOf(sound),l=>setLevel(sound,l))}
    <Card><p><strong>Feels like: </strong>{severity[levelOf(sound)].detail}</p><Pattern item={severity[levelOf(sound)]}/><Btn onClick={()=>feel(levelOf(sound))}>Feel this alert</Btn></Card>
    {sound===2&&levelOf(sound)===4&&<Notice warning text="Fire alarm is off in this mode. You may miss a fire. Turn it on unless you are sure."/>}
    <label className="grid font-bold">Sensitivity<input className="min-h-12 w-full accent-(--hm-primary)" type="range" value={sensitivity[keyFor(sound)]??50} onChange={e=>setSensitivity(o=>({...o,[keyFor(sound)]:+e.target.value}))}/><span className="flex flex-wrap justify-between gap-2 text-sm"><span>Fewer alerts</span><span>Notice more</span></span></label>
    <Btn icon="pause" onClick={()=>{if(muted(sound))setMutes(o=>({...o,[keyFor(sound)]:0}));else mute(sound)}}>{muted(sound)?'Unmute':'Mute this sound for 1 hour'}</Btn>
  </div>

  if(introStep>=0||scene==='intro-test'){
    const headings=['Welcome','Microphone','Notifications','Location for SOS']
    const next=()=>go(onboarding[introStep+1]??'home')
    body=<div className="grid gap-5">
      {introStep>=0&&<div className="grid gap-2"><p className={labelClass}>Step {introStep+1} of 4</p><div className="grid grid-cols-4 gap-2" aria-hidden="true">{onboarding.map((s,i)=><i key={s} className={`h-1.5 rounded-full ${i<=introStep?'bg-(--hm-primary)':'bg-(--hm-primary-container)'}`}/>)}</div></div>}
      <div className="grid min-h-28 place-items-center rounded-3xl bg-(--hm-primary-container) text-(--hm-on-surface)"><Icon name={['ear','mic','bell','shield'][introStep]??'bell'} size={64}/></div>
      <h2 className="text-[2rem] font-bold leading-tight">{headings[introStep]??'Test an alert'}</h2>
      {introStep===0&&<p>HearMe tells you about important sounds and helps you talk face to face.</p>}
      {introStep===1&&<><p>HearMe needs the microphone to notice sounds like the doorbell and fire alarm.</p><p>You can choose whether to allow it in the Android permission dialog.</p></>}
      {introStep===2&&<><p>Allow notifications so HearMe can tell you about sounds when you’re not in the app.</p><Toggle label="Full-screen alerts" on={!!perms.full} change={()=>setPerms(p=>({...p,full:!p.full}))}/><Card><h3 className="text-xl font-bold">Keep HearMe running</h3><p>{batteryHint}</p><Btn pressed={!!perms.battery} onClick={()=>setPerms(p=>({...p,battery:!p.battery}))}>Allow HearMe to keep running</Btn></Card></>}
      {introStep===3&&<p>Location is optional. Allow location so your SOS message includes where you are.</p>}
      {introStep<0&&<p>See what an alert looks like before you start using HearMe.</p>}
    </div>
    footer=introStep>=0?<div className="grid grid-cols-2 gap-2"><Btn onClick={next}>Skip</Btn><Btn kind="primary" onClick={()=>introStep===0?next():setOverlay(headings[introStep])}>Next</Btn></div>:<div className="grid gap-2"><Btn onClick={()=>go('home')}>Skip</Btn><Btn kind="primary" onClick={()=>{setTestReturn('home');setTestLevel(0);go('test')}}>Test an alert</Btn></div>
    if(overlay) modal=<Overlay title={overlay} close={()=>setOverlay('')}><p>Simulated Android permission prompt. No device permissions are requested.</p><Btn onClick={next}>Don't allow</Btn><Btn kind="primary" onClick={()=>{setPerms(p=>({...p,[overlay]:true}));next()}}>Allow</Btn></Overlay>
  } else if(isHome) {
    const running=live&&['home','empty-alerts'].includes(scene)
    const error=errors[scene]
    const hero=running?t('Listening for sounds'):scene==='paused'?pause?`Paused until ${until(pause)}`:'Paused until 3:40 PM':scene==='starting'?t('Preparing sound detection...'):error?'HearMe is NOT listening':t('Listening is off')
    const activeCount=[...sounds,...customSounds].filter((_,i)=>levelOf(i,currentMode)!==4&&!muted(i,currentMode)).length
    body=<div className={gap}>
      <Card label="Status Hero Card" tonal><span className="flex items-center gap-2 text-sm font-bold"><Icon name={running?'sound':scene==='paused'?'pause':error?'sos':'mic'}/>{running?(rtlMode?'آوازوں کے انتباہات':'SOUND DETECTION'):(rtlMode?'موجودہ حالت':'STATUS')}</span><div aria-live="polite"><h2 className={titleClass}>{hero}</h2><p className="mt-1 font-bold">{rtlMode?`موڈ: ${t(currentMode)} — ${activeCount} آوازیں فعال`:`Mode: ${currentMode} - ${activeCount} sounds on`}</p></div>{error?<Notice warning text={error[0]} action={error[1]} fix={()=>error[2]==='starting'?listen():go(error[2])}/>:<Toggle label={rtlMode?'آوازیں سنیں':'Listening'} on={running} change={()=>{if(running){setLive(false);go('off')}else listen()}}/>}<p>{t('HearMe works even when the screen is off. Tap the switch to stop.')}</p></Card>
      <Card label="Mic Level Meter"><Meter label={meterLabel} active={running}/></Card>
      <section className="grid gap-3"><h2 className="text-xl font-bold">{t('Where are you?')}</h2>{chipRow(currentMode,changeMode)}</section>
      {scene==='paused'?<Btn kind="primary" onClick={listen}>{t('Resume now')}</Btn>:running?<Btn icon="pause" onClick={pauseHour}>{t('Pause 1 hour')}</Btn>:null}
      <section className="grid gap-2"><div className="flex flex-wrap items-center justify-between gap-2"><h2 className="text-xl font-bold">{t('Recent alerts')}</h2><Btn kind="plain" icon="chevron" onClick={()=>{setHistoryFilter('Alerts');go('history')}}>{t('See all')}</Btn></div>
        {scene==='empty-alerts'||!history.some(h=>h.kind==='Alerts')?<Card><p>No alerts yet. When HearMe hears an important sound, it will show here.</p></Card>:history.filter(h=>h.kind==='Alerts').slice(0,3).map(h=>{const i=sounds.indexOf(h.title);return <article key={h.id} className={`${bodyCard} flex flex-wrap items-center gap-3`} aria-label={`Alert Card / ${h.title}`}><Icon name={soundIcons[i]??'bell'}/><div className="min-w-0 flex-1"><p className="font-bold">{i<0?h.title:soundName(i)}</p><p className="text-sm">{rtlMode?({1:'ابھی',2:'۲۰ منٹ پہلے',3:'۴۵ منٹ پہلے'} as Record<number,string>)[h.id]??'آج':h.time}</p></div><Pill index={levels[i]??0} text={t(severity[levels[i]??0].name)}/></article>})}
      </section>
      <Card><h2 className="text-xl font-bold">{t('Talk to someone')}</h2><div className="flex flex-wrap gap-2"><Btn kind="primary" icon="talk" onClick={()=>go('listen')}>{t('Start talking')}</Btn><Btn onClick={()=>go('type')}>{t('Type to speak')}</Btn></div></Card>
      <Btn icon="sos" onClick={()=>go('contacts')}>{t('Send SOS')}</Btn>
    </div>
  } else if(isSoundList) {
    body=<div className={wide?'grid gap-4 @min-[450px]/device:grid-cols-[1fr_1fr]':gap}><div className={gap}>
      <h2 className="text-xl font-bold">{t('Choose a mode to change its alerts:')}</h2>{chipRow(editMode,m=>{setEditMode(m);if(scene==='fire-off')go('sounds')})}
      <p>{editMode==='Home'?t('Doorbell, baby crying and alarms alert you strongly.'):rtlMode?'درج ذیل آوازوں کے انتباہات بدلیں۔':`Change which sounds alert you in ${editMode} mode.`}</p>
      {currentMode===editMode?<Notice text={t('This is the mode you are using now.')}/>:<Btn kind="primary" onClick={()=>changeMode(editMode)}>{`Use ${editMode} mode now`}</Btn>}
      <div className="grid gap-2">{[...sounds,...customSounds].map((s,i)=><button key={s} className={`${bodyCard} flex min-h-12 w-full flex-wrap items-center gap-2 text-start active:bg-(--hm-primary-container)`} onClick={()=>{setSound(i);go('detail','instant')}}><Icon name={soundIcons[i]??'sound'}/><span className="min-w-0 grow font-bold">{soundName(i)}{muted(i)&&<span className="block text-sm">Alerts return {timeOf(i)}</span>}</span><Pill index={levelOf(i)} text={t(severity[levelOf(i)].name)}/></button>)}</div>
      <Card><Btn icon="mic" onClick={()=>go('add-name')}>{t('Add my own sound')}</Btn></Card><Card><Btn icon="sound" onClick={()=>go(live?'check-wait':'check-off')}>{t('Sound check')}</Btn></Card>
    </div>{wide&&<div className={`${bodyCard} self-start @min-[450px]/device:sticky @min-[450px]/device:top-0`}><h2 className={`${titleClass} mb-3`}>{soundName(sound)}</h2>{detail}</div>}</div>
    if(!wide&&isDetail){const close=()=>go(trail.current.pop()??'sounds','instant',false);modal=<Overlay title={soundName(sound)} sheet close={close}>{detail}{toast&&<div role="status" className="grid gap-2 rounded-xl bg-(--hm-primary-container) p-3">{toast.text}{toast.undo&&<Btn onClick={()=>{toast.undo?.();setToast(null)}}>Undo</Btn>}</div>}<Btn onClick={close}>{t('Close')}</Btn></Overlay>}
  } else if(scene.startsWith('check')) {
    const best=scene==='check'
    body=<div className={gap}><h2 className={titleClass}>Sound check</h2><Card><Meter label={meterLabel} active={scene!=='check-off'} hint="Clap your hands: the bar should jump."/></Card>
      {scene==='check-off'?<Notice text="Listening is off, so there is nothing to show" action="Start listening" fix={()=>{setLive(true);go('check-wait')}}/>:scene==='check-wait'?<p role="status">Waiting for the first second of sound...</p>:<><h3 className="text-xl font-bold">The model hears (top 5)</h3><Card><p className="text-sm font-bold">Alert threshold: 70%</p>{[0,1,4,5,8].map((s,i)=>{const v=(best?[86,49,29,18,9]:scene==='check-close'?[79,77,32,20,9]:[26,18,14,10,5])[i];return <div key={s} className="grid gap-1"><div className="flex justify-between gap-2 text-sm"><span>{sounds[s]}</span><b>{v}%</b></div><div className="relative h-3 rounded-full bg-(--hm-primary-container)"><div className="h-full rounded-full bg-(--hm-primary)" style={{width:`${v}%`}}/><i className="absolute inset-y-[-2px] start-[70%] border-s-2 border-dashed border-(--hm-on-surface)"/></div></div>})}</Card><Notice text={best?'Best match: Doorbell':scene==='check-close'?'Two sounds are too close to call - no alert':'No supported sound right now'}/></>}
    </div>
  } else if(scene.startsWith('add-')) {
    const step=['add-name'].includes(scene)?0:['add-record','add-silent','add-fail'].includes(scene)?1:scene==='add-alert'?2:3
    body=<div className={gap}><h2 className={titleClass}>Add my own sound</h2><p className="font-bold">Step {step+1} of 4: {['Name','Record','Alert','Test'][step]}</p><ol className="flex flex-wrap gap-2 text-sm font-bold">{['Name','Record','Alert','Test'].map((x,i)=><li key={x} aria-current={i===step?'step':undefined} className={`rounded-lg px-2 py-1 ${i===step?'bg-(--hm-primary) text-(--hm-on-primary)':'bg-(--hm-primary-container)'}`}>{i+1}. {x}</li>)}</ol>
      {step===0&&<label className="grid gap-2 font-bold">Name<input className={field} value={word} onChange={e=>setWord(e.target.value)} placeholder="Cooker whistle"/></label>}
      {step===1&&<><Card><p>{clips} of 3 recorded (minimum 3)</p><p>Each clip is 3 seconds.</p><Meter label="Recording level (sample)" active={record}/><Btn kind="primary" icon="mic" disabled={record} onClick={()=>setRecord(true)}>{record?'Recording for 3 seconds...':'Tap to record'}</Btn><Btn disabled={!clips||record} onClick={()=>setClips(n=>n-1)}>Remove last recording</Btn></Card>{['add-silent','add-fail'].includes(scene)&&<Notice warning text={scene==='add-silent'?'HearMe heard mostly silence... Move closer to the sound.':'Recording failed... The microphone did not record a clip.'} action="Try recording again" fix={()=>go('add-record')}/>}</>}
      {step===2&&<><h3 className="font-bold">Alert level</h3>{levelRow(customLevel,setCustomLevel)}<Card><Pattern item={severity[customLevel]}/><p>{severity[customLevel].detail}</p></Card></>}
      {step===3&&(scene==='add-saved'?<Notice text={`Saved. HearMe will now notice your ${word||'Cooker whistle'}.`}/>:scene==='add-testing'?<Card><p role="status">Listening for 8 seconds... play the sound now.</p><Meter label="Test sound level (sample)" active/></Card>:scene==='add-pass'?<Notice text={`HearMe noticed your ${word||'Cooker whistle'}!`}/>:scene==='add-miss'?<Notice text="HearMe did not notice it this time. More recordings usually help." action="Record more" fix={()=>go('add-record')}/>:<p>Play the sound after you start the test.</p>)}
    </div>
    footer=<div className="grid gap-2">{step<3?<Btn kind="primary" disabled={step===0?!word.trim():step===1?clips<3||record:false} onClick={()=>go(['add-record','add-alert','add-test'][step])}>Next</Btn>:scene==='add-test'?<Btn kind="primary" onClick={()=>go('add-testing')}>Start test</Btn>:scene==='add-pass'?<Btn kind="primary" onClick={()=>{setCustomSounds(s=>s.includes(word)?s:[...s,word||'Cooker whistle']);go('add-saved')}}>Save</Btn>:scene==='add-saved'?<Btn kind="primary" onClick={()=>go('sounds')}>Done</Btn>:null}</div>
  } else if(isCaption||isType){
    const ready=scene==='conversation'
    const running=ready||['caption-start','caption-wait','caption-hear'].includes(scene)
    const captionStatus:Record<string,string>={'caption-start':'Starting the microphone...','caption-wait':'Listening - waiting for speech','caption-hear':'Hearing speech...'}
    const error=errors[scene]
    const tab=<div role="group" aria-label={t('Talk')} className="grid grid-cols-2 gap-2">{['Listen','Type'].map((x,i)=><Btn key={x} kind={Boolean(i)===isType?'primary':'outline'} pressed={Boolean(i)===isType} onClick={()=>go(i?'type':'listen')}>{t(x)}</Btn>)}</div>
    body=<div className={gap}>{tab}
      {error&&<Notice warning text={error[0]} action={error[1]} fix={()=>go(error[2])}/>}
      {isCaption?(running?<><Notice text={t(offlineText)}/>{captionStatus[scene]&&<p role="status" className="font-bold">{t(captionStatus[scene])}</p>}
        {ready&&captions&&<><div className="grid gap-3" aria-label="Caption bubbles" style={{fontSize:`${captionSize/16}em`}}><article className={`${bodyCard} me-6`}><p className="text-sm font-bold">{t('Other person')}</p><p>{rtlMode?'کیا ہم دو بجے مل سکتے ہیں؟':'Can we meet at two?'}</p></article><article className={`${bodyCard} ms-6 bg-(--hm-primary-container)!`}><p className="text-sm font-bold">{t('Me')}</p><p>{rtlMode?'جی، دو بجے ٹھیک رہے گا۔':'Yes, two works for me.'}</p></article><article className={`${bodyCard} me-6`}><p className="text-sm font-bold">{t('Other person')}</p><p>{rtlMode?<>ہم <u>مرکزی دروازے</u> پر ملیں گے۔</>:<>I’ll meet you at the <u>main entrance</u>.</>}</p></article></div><p className="text-sm">{t('Underlined = HearMe is not sure. Ask them to repeat.')}</p>
          <div className="flex flex-wrap gap-2"><Btn onClick={()=>setCaptionSize(s=>Math.min(32,s+2))}>{t('Bigger caption text')}</Btn><Btn onClick={()=>setCaptionSize(s=>Math.max(16,s-2))}>{t('Smaller caption text')}</Btn><Btn onClick={()=>{setCaptions(false);notify('Cleared',()=>setCaptions(true))}}>{t('Clear conversation')}</Btn></div></>}
      </>:!error&&<Card><Icon name="talk" size={36}/><p>{t('Tap Start captions, then put the phone between you and the other person. Their words appear here.')}</p></Card>)
      :<><label className="grid gap-2 font-bold">{t('Type to speak...')}<textarea className={`${field} min-h-32`} value={type} onChange={e=>setType(e.target.value)} placeholder={t('Type to speak...')}/></label>
        {['speaking','voice-wait'].includes(scene)&&<p role="status" className="font-bold">{scene==='speaking'?'Speaking...':'The voice is getting ready...'}</p>}
        <label className="grid font-bold">{rtlMode?`بولنے کی رفتار: ${speed.toFixed(1)} گنا`:`Speaking speed: ${speed.toFixed(1)}x`}<input className="min-h-12 accent-(--hm-primary)" type="range" min=".5" max="2" step=".1" value={speed} onChange={e=>setSpeed(+e.target.value)}/></label>
        <Card><h3 className="text-xl font-bold">{t('Quick phrases')}</h3><p>{t('Tap a phrase to speak it at once.')}</p><div className="flex flex-wrap gap-2">{phrases.map(p=><Btn key={p} onClick={()=>say(p)}>{p}</Btn>)}</div><Btn disabled={!type.trim()} onClick={()=>{setPhrases(s=>[...new Set([...s,type.trim()])]);notify(rtlMode?'جملہ محفوظ ہو گیا۔':'Saved as quick phrase')}}>{t('Save as quick phrase')}</Btn></Card>
        <Card><h3 className="text-xl font-bold">{t('Recently said')}</h3>{said.length?said.map(p=><Btn key={p} onClick={()=>say(p)}>{p}</Btn>):<p>{rtlMode?'ابھی کوئی جملہ نہیں۔':'No phrases spoken yet.'}</p>}</Card><Btn disabled={!type.trim()} onClick={()=>go('show-card')}>{t('Show card')}</Btn>
      </>}
    </div>
    if(!error) footer=<Btn kind="primary" icon={isType?'sound':'mic'} disabled={isType&&(!type.trim()||scene==='speaking')} onClick={()=>isType?say(type):running?go('listen'):(setCaptions(true),go('caption-start'))}>{t(isType?'Speak':running?'Stop captions':'Start captions')}</Btn>
  } else if(scene==='show-card') {
    body=<div className="grid min-h-[60dvh] place-items-center bg-black p-4 text-center text-white"><p className={`break-words text-[clamp(2rem,8vw,4rem)] font-bold leading-tight ${flip?'rotate-180':''}`}>{type||'Can you help me, please?'}</p></div>
    footer=<Btn icon="history" onClick={()=>setFlip(!flip)}>{t('Turn around')}</Btn>
  } else if(isSettings) {
    const pref=(name:string)=><Toggle key={name} label={name} on={prefs[name]??false} change={()=>{if(name==='Online captions'&&!prefs[name])setOverlay('online');else setPrefs(p=>({...p,[name]:!p[name]}))}}/>
    const accordion=(name:string,child:ReactNode,open=false)=><details key={name} className={`${bodyCard} p-0!`} open={open||undefined}><summary className="min-h-12 cursor-pointer px-4 py-3 font-bold">{name}</summary><div className="grid gap-3 px-4 pb-4">{child}</div></details>
    const chooseColour=(v:string)=>{setColour(v);setMode(v==='Dark'||(v==='Same as phone'&&matchMedia('(prefers-color-scheme: dark)').matches)?'Dark':v==='High contrast (outdoors)'?'High-contrast-outdoors':'Light')}
    body=<div className="grid gap-2">
      {accordion('Alert style',<>{['Vibration','Camera light flash','Allow full-screen alerts'].map(pref)}<p className="text-sm">Camera light flash blinks at 1 Hz at most.</p></>,true)}
      {accordion('Sound detection',<>{pref('Hear distant sounds better')}<Btn onClick={()=>go('test-alerts')}>Test my alerts</Btn></>)}
      {accordion('Language and reading',<><label className="grid gap-1 font-bold">Language<select className={field} value={language} onChange={e=>setLanguage(e.target.value)}><option>English</option><option>اردو</option></select></label><label className="grid font-bold">Text size<input className="min-h-12 accent-(--hm-primary)" type="range" min="1" max="2" step=".1" value={textScale} onChange={e=>setTextScale(+e.target.value)}/></label><p style={{fontSize:`${textScale}em`}}>This is how text will look in HearMe.</p><label className="grid gap-1 font-bold">Colours<select className={field} value={colour} onChange={e=>chooseColour(e.target.value)}>{['Light','Dark','Same as phone','High contrast (outdoors)'].map(c=><option key={c}>{c}</option>)}</select></label></>)}
      {accordion('Emergency',<><Btn icon="shield" onClick={()=>go('contacts')}>{contacts.length} contacts</Btn><Btn onClick={()=>go('sos')}>Send SOS now</Btn></>)}
      {accordion('Privacy and data',<>{pref('Online captions')}<label className="grid gap-1 font-bold">Delete history automatically after<select className={field} value={retention} onChange={e=>setRetention(e.target.value)}>{['Never','7 days','30 days','90 days'].map(s=><option key={s}>{s}</option>)}</select></label><Btn onClick={()=>setOverlay('delete-data')}>Delete all my data</Btn></>,scene==='online'||scene==='delete-data')}
      {[['Keep HearMe running','battery'],['History','history'],['Help and about','help'],['Show the introduction again','onboarding']].map(([label,target])=><Btn key={label} icon="chevron" onClick={()=>go(target)}>{label}</Btn>)}
    </div>
    const intent=overlay||(['online','delete-data'].includes(scene)?scene:'')
    const close=()=>{setOverlay('');if(intent===scene)go('settings')}
    if(intent==='online')modal=<Overlay close={close} title="Turn on online captions?"><p>Online captions send speech to a speech service over the internet to turn it into text. Only turn this on if everyone in the conversation agrees.</p><div className="flex flex-wrap gap-2"><Btn onClick={close}>Cancel</Btn><Btn kind="primary" onClick={()=>{setPrefs(p=>({...p,'Online captions':true}));close()}}>Yes, turn on</Btn></div></Overlay>
    if(intent==='delete-data')modal=<Overlay close={close} title="Delete all data?"><p>This deletes your history, emergency contacts, quick phrases and custom sounds. It cannot be undone.</p><div className="flex flex-wrap gap-2"><Btn onClick={close}>Cancel</Btn><Btn kind="danger" onClick={()=>{setHistory([]);setContacts([]);setPhrases([]);setSaid([]);setCustomSounds([]);setPrefs(defaultPrefs);setConfig({});setMutes({});close();notify('All sample data deleted.')}}>Delete everything</Btn></div></Overlay>
  } else if(scene.startsWith('contact')||scene==='sos') {
    if(scene==='sos')body=<div className={gap}><h2 className={titleClass}>Send SOS</h2><p>{sosHint}</p><Card><strong>Message preview</strong><p>I need help. Please contact me.</p><p>{contacts.length?contacts.map(c=>c.name).join(', '):'No contacts yet.'}</p></Card><Btn kind="primary" disabled={!contacts.length} onClick={()=>setOverlay('sos')}>Open messages</Btn>{!contacts.length&&<Btn onClick={()=>go('contact-add')}>Add contact</Btn>}</div>
    else if(scene==='contact-add'||scene==='contact-invalid'){
      const nameMissing=!contactName.trim(),phoneInvalid=!/^\+?[\d\s()-]{7,20}$/.test(phone)||phone.replace(/\D/g,'').length<7
      body=<div className={gap}><h2 className={titleClass}>Add contact</h2><label className="grid gap-1 font-bold">Name<input value={contactName} onChange={e=>setContactName(e.target.value)} className={field} aria-invalid={validation&&nameMissing}/>{validation&&nameMissing&&<span className="text-sm text-(--hm-error)">Enter a name for this contact.</span>}</label><label className="grid gap-1 font-bold">Phone number<input value={phone} type="tel" onChange={e=>setPhone(e.target.value)} className={field} aria-invalid={validation&&phoneInvalid}/>{validation&&phoneInvalid&&<span className="text-sm text-(--hm-error)">Enter a valid phone number with at least 7 digits.</span>}</label></div>
      footer=<Btn kind="primary" onClick={()=>{setValidation(true);if(!nameMissing&&!phoneInvalid){setContacts(c=>[...c,{name:contactName.trim(),phone:phone.trim()}]);setContactName('');setPhone('');setValidation(false);go('contacts')}}}>Save contact</Btn>
    } else if(scene==='contact-location')body=<div className={gap}><h2 className={titleClass}>Location for SOS</h2><p>Allow location so your SOS message includes where you are...</p><Btn pressed={!!perms.Location} onClick={()=>setPerms(p=>({...p,Location:!p.Location}))}>{perms.Location?'Location allowed':'Allow location'}</Btn></div>
    else body=<div className={gap}><h2 className={titleClass}>Emergency contacts</h2><p>{sosHint}</p>{contacts.length?contacts.map((c,i)=><Card key={`${c.name}-${i}`}><p><strong>{c.name}</strong><br/>{c.phone}</p><Btn onClick={()=>{setRemoveName(c.name);setOverlay('remove')}}>{`Remove ${c.name}`}</Btn></Card>):<Card><p>No contacts yet.</p></Card>}<Btn onClick={()=>go('contact-location')}>Location for SOS</Btn></div>
    if(['contacts','contacts-empty','contact-remove'].includes(scene))footer=<Btn kind="primary" onClick={()=>{setValidation(false);go('contact-add')}}>Add contact</Btn>
    if(overlay==='remove'||scene==='contact-remove')modal=<Overlay title={`Remove ${removeName}?`} close={()=>go('contacts')}><p>They will no longer get your SOS message.</p><Btn onClick={()=>go('contacts')}>Cancel</Btn><Btn kind="danger" onClick={()=>{setContacts(c=>c.filter(x=>x.name!==removeName));go('contacts')}}>Remove</Btn></Overlay>
    if(overlay==='sos')modal=<Overlay title="Messages handoff" close={()=>setOverlay('')}><p>This is a preview. HearMe would open your messages app with the SOS draft. Nothing has been sent.</p><Btn kind="primary" onClick={()=>setOverlay('')}>Close</Btn></Overlay>
  } else if(scene.startsWith('history')||scene==='delete-history') {
    const rows=history.filter(x=>(historyFilter==='All'||x.kind===historyFilter)&&x.title.toLowerCase().includes(query.trim().toLowerCase()))
    body=<div className={gap}><h2 className={titleClass}>History</h2>{chipRow(historyFilter,setHistoryFilter,['All','Alerts','Conversations'])}
      <label className="grid gap-1 font-bold">Search alerts and conversations<input className={field} type="search" placeholder="Search alerts and conversations" value={query} onChange={e=>setQuery(e.target.value)}/></label>
      {rows.length?rows.map(h=><div className={`${bodyCard} flex flex-wrap items-center justify-between gap-2`} key={h.id} onPointerDown={e=>{gesture.current={id:h.id,x:e.clientX,y:e.clientY}}} onPointerUp={e=>{const g=gesture.current;gesture.current=null;if(g?.id===h.id&&Math.abs(e.clientX-g.x)>55&&Math.abs(e.clientY-g.y)<25)del(h.id)}} style={{touchAction:'pan-y'}}><div><strong>{h.title}</strong><p className="text-sm">{h.kind} · {h.time}</p></div><Btn onClick={()=>del(h.id)}>Delete</Btn></div>):<Card><p>{history.length?'No matching items.':'Nothing here yet.'}</p></Card>}
      {!!history.length&&<Btn onClick={()=>setOverlay('delete-history')}>Delete all history</Btn>}
    </div>
    if(scene==='delete-history'||overlay==='delete-history')modal=<Overlay title="Delete all history?" close={()=>go('history')}><p>This deletes all saved alerts and conversations from History.</p><Btn onClick={()=>go('history')}>Cancel</Btn><Btn kind="danger" onClick={()=>{const old=history;setHistory([]);go('history');notify('Deleted',()=>setHistory(old))}}>Delete all history</Btn></Overlay>
  } else if(scene==='test-alerts'||scene==='help'||scene==='battery'){
    const qa=[['Why is HearMe not listening?','Check the Home status card for the cause and the next step.'],['What happens when I pause alerts?','Sound alerts stop until the pause ends or you tap Resume now.'],['Why are sound alerts paused during captions?','Captions use the microphone. Sound alerts restart when you stop captions.'],['How do I send SOS?','Choose Send SOS. Check the message in your messages app and tap Send yourself.'],['What if an alert is wrong?','Tap Wrong alert? on the alert to mark it as wrong.']]
    body=scene==='battery'?<div className={gap}><h2 className={titleClass}>Keep HearMe running</h2><p>{batteryHint}</p><Btn onClick={()=>{setPerms(o=>({...o,battery:true}));notify('Battery setting allowed in this preview.')}}>Open battery settings</Btn></div>:<div className={gap}><h2 className={titleClass}>{scene==='help'?'The four alert levels':'Test my alerts'}</h2>{severity.slice(0,4).map((s,i)=><Card key={s.name}><Pill index={i}/><p><strong>Feels like: </strong>{s.detail}</p><Pattern item={s}/>{scene==='test-alerts'&&<div className="flex flex-wrap gap-2"><Btn onClick={()=>feel(i)}>Feel this alert</Btn><Btn kind="primary" onClick={()=>{setTestLevel(i);go('test')}}>Test an alert</Btn></div>}</Card>)}
      {scene==='help'&&<><h3 className="text-xl font-bold">Quick answers</h3>{qa.map(([q,a])=><details className={`${bodyCard} p-0!`} key={q}><summary className="min-h-12 cursor-pointer px-4 py-3 font-bold">{q}</summary><p className="px-4 pb-4">{a}</p></details>)}<Card><h3 className="text-xl font-bold">Safety</h3><p>HearMe may miss sounds or mistake one sound for another. Do not use it instead of a smoke alarm or other safety equipment.</p></Card></>}
    </div>
  } else if(full||scene==='medium') {
    const i=scene==='high'?1:scene==='medium'?2:scene==='test'?testLevel:0
    const s=severity[i], detected=['Fire / smoke alarm','Siren','Baby crying','Doorbell'][i]
    const test=scene==='test'
    const fill=fullScreenFills(mode)[i]??'var(--hm-on-surface)'
    const fg=i===3?'var(--hm-surface)':'#FFFFFF'
    const acknowledge=()=>go(test?testReturn:'home','instant',false)
    body=<section aria-label={`Sound alert / ${s.name}`} className={`grid min-w-0 content-start gap-5 rounded-2xl p-5 ${full?'min-h-[min(68dvh,560px)] content-center':''}`} style={{background:fill,color:fg}}>
      {test&&<p className="rounded-lg border border-current p-3 text-center font-bold">TEST - this is only a test</p>}
      <div className="grid justify-items-center gap-3 text-center"><p className="text-sm font-bold tracking-[.14em]">SOUND ALERT</p><Icon name={s.icon} size={full?96:40}/><h2 className="text-[clamp(1.75rem,6vw,2.5rem)] font-bold leading-tight">Possible {detected}</h2><p>Detected just now - {currentMode} mode</p><p className="font-bold">{scene==='critical-low'?'Confidence: Low - please check':'Confidence: High'}</p><span>{s.name}</span><Pattern item={s}/></div>
      {scene==='medium'&&<p className="text-center text-sm">This banner hides after about 10 seconds.</p>}
      <div className="grid gap-2"><button className="min-h-14 rounded-full bg-white px-4 py-2 text-xl font-bold active:scale-[.98]" style={{color:i===3?'#14212B':fill}} onClick={acknowledge}>I am aware</button>{!test&&<><div className="flex flex-wrap justify-center gap-2"><Btn kind="plain" onClick={()=>{go('home','instant',false);mute(i===0?2:i===1?8:4,currentMode)}}>Mute this sound for 1 hour</Btn><Btn kind="plain" onClick={()=>{go('home','instant',false);notify(wrongText)}}>Wrong alert?</Btn></div><Btn kind="plain" onClick={()=>go('contacts')}>Send SOS to family</Btn></>}</div>
    </section>
  } else if(system){
    const tile=scene.startsWith('tile-')
    body=<div className={gap}><p className="text-sm font-bold uppercase tracking-wide">Android system preview</p>{tile?<Card tonal><Toggle label="HearMe listening" on={scene==='tile-on'} change={()=>{setLive(scene!=='tile-on');go(scene==='tile-on'?'tile-off':'tile-on')}}/><p>{scene==='tile-paused'?'Paused':scene==='tile-on'?'On':'Off'}</p></Card>:<Card><Icon name={scene==='problem'?'sos':'bell'}/><h2 className={titleClass}>{scene==='ongoing'?'HearMe is listening':scene==='problem'?'HearMe is NOT listening':'Possible Fire / smoke alarm'}</h2><p>{scene==='ongoing'?'Home mode - Tap to open':scene==='problem'?'Sound detection stopped.':'SOUND ALERT · Just now'}</p><Btn kind="primary" onClick={()=>scene==='problem'?listen():go(scene==='locked'?'critical':'home')}>{scene==='problem'?'Restart':scene==='locked'?'Open alert':'Open HearMe'}</Btn></Card>}</div>
  } else if(scene.startsWith('toast-')) {
    body=<div className={gap}><h2 className={titleClass}>Alert feedback</h2><Notice text={scene==='toast-muted'?mutedText:wrongText} action={scene==='toast-muted'?'Undo':undefined} fix={()=>{setMutes(o=>({...o,[keyFor(2,currentMode)]:0}));go('home')}}/><Btn onClick={()=>go('home')}>Back to Home</Btn></div>
  } else body=<p>Select a frame.</p>

  const nav=<nav aria-label="HearMe navigation" className={`grid gap-2 ${wide?'grid-cols-2 @min-[480px]/device:grid-cols-1':'grid-cols-4'} `}>{['Home','Sounds','Talk','Settings'].map((n,i)=><button key={n} aria-current={navTarget===n?'page':undefined} onClick={()=>goNav(n)} className={`grid min-h-12 min-w-0 justify-items-center gap-0.5 rounded-xl px-0.5 py-1 text-center text-sm font-bold leading-tight [overflow-wrap:anywhere] active:ring-2 ${navTarget===n?'bg-(--hm-primary-container)':''}`}><Icon name={['home','sound','talk','settings'][i]} size={19}/>{t(n)}</button>)}</nav>
  const rootNav=!!navTarget&&!full
  const back=()=>go(trail.current.pop()??(isSoundList||scene.startsWith('add-')||scene.startsWith('check')?'sounds':scene==='show-card'?'type':scene==='contact-add'||scene==='contact-invalid'||scene==='contact-location'?'contacts':groups[3].frames.some(([id])=>id===scene)?'settings':'home'),'back',false)
  useEffect(()=>{
    const exit=(e:KeyboardEvent)=>{
      if(e.key!=='Escape'||overlay||isDetail||document.querySelector('dialog[open]'))return
      if(trail.current.length||scene!=='home'){e.preventDefault();back()}
    }
    window.addEventListener('keydown',exit);return()=>window.removeEventListener('keydown',exit)
  })
  const activeToast=toast??(scene==='history-deleted'?{text:'Deleted',undo:()=>{setHistory(historySeed);go('history')}}:null)
  const alertFill=full?fullScreenFills(mode)[scene==='high'?1:scene==='test'?testLevel:0]??'var(--hm-on-surface)':undefined
  return <article aria-label={localScene} lang={rtlMode?'ur':'en'} dir={rtlMode?'rtl':'ltr'} className={`@container/device mx-auto flex h-[min(800px,calc(100dvh-24px))] min-h-[min(540px,90dvh)] min-w-0 max-w-full flex-col overflow-hidden rounded-[26px] border border-(--hm-outline) bg-(--hm-background) text-(--hm-on-surface) shadow-lg ${wide?'w-[600px]':'w-[360px]'} ${rtlMode?'font-urdu':''}`} style={full?{background:alertFill,color:'#FFFFFF'}:undefined}>
    {!full&&<div aria-hidden="true" className="flex items-center justify-between px-4 pt-2 text-xs font-bold"><span>9:41</span><div className="flex items-center gap-1"><Icon name="sound" size={14}/><span>●</span><span className="h-2 w-4 rounded-[2px] border border-current bg-current"/></div></div>}
    {!full&&<header className="flex min-h-14 shrink-0 flex-wrap items-center gap-2 border-b border-(--hm-card-outline) px-4 py-1"><div className="flex min-w-0 flex-1 flex-wrap items-center gap-2">{!rootNav&&introStep<0&&scene!=='intro-test'&&<Btn kind="plain" icon="back" onClick={back}>{t('Back')}</Btn>}<h1 className={`${titleClass} min-w-0 [overflow-wrap:anywhere]`}>{title}</h1></div>{isHome&&!rtlMode&&<span className="rounded-full bg-(--hm-primary-container) px-2 py-1 text-xs font-bold">{scene==='paused'?'PAUSED':scene==='starting'?'STARTING':live&&!errors[scene]&&scene!=='off'?'ACTIVE':'OFF'}</span>}</header>}
    <div className="flex min-h-0 flex-1"><div className={`hidden w-24 shrink-0 border-e border-(--hm-card-outline) p-2 ${wide&&rootNav?'@min-[480px]/device:block':''}`}>{nav}</div>
      <div className="flex min-w-0 flex-1 flex-col"><div className={`min-h-0 flex-1 overflow-y-auto overscroll-contain [overflow-wrap:anywhere] ${full?'p-0':'p-4'}`} ref={scroll}>{body}</div>
      {(footer||activeToast||rootNav)&&<div className={`grid max-h-[45%] shrink-0 gap-2 overflow-y-auto border-t border-(--hm-card-outline) bg-(--hm-surface) px-3 py-2 ${wide&&rootNav&&!footer&&!activeToast?'@min-[480px]/device:hidden':''}`}>{activeToast&&<div role="status" className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-(--hm-primary-container) p-2 text-sm"><span>{t(activeToast.text)}</span>{activeToast.undo&&<Btn onClick={()=>{activeToast.undo?.();setToast(null)}}>{t('Undo')}</Btn>}<Btn kind="plain" onClick={()=>{if(scene==='history-deleted')go('history');setToast(null)}}>{t('Close')}</Btn></div>}{footer}{rootNav&&<div className={wide?'@min-[480px]/device:hidden':''}>{nav}</div>}</div>}
      </div>
    </div>{modal}
  </article>
}

function StudioHeading({number,title,children}:{number:string;title:string;children:ReactNode}) {
  return <header className="flex min-w-0 flex-wrap items-center justify-between gap-4 rounded-[26px] bg-[#0d414f] px-6 py-7 text-white sm:px-9">
    <div><p className="text-xs font-bold uppercase tracking-[.17em] text-[#b6eddf]">{number} / HearMe design documentation</p><h1 className="mt-2 text-3xl font-bold tracking-tight sm:text-4xl">{title}</h1><p className="mt-2 max-w-[60ch] text-base text-[#e0f2f3]">{children}</p></div><span className="grid size-14 place-items-center rounded-2xl border border-[#82b6b7] bg-[#1b5260] text-[#b6eddf]"><Icon name="grid" size={27}/></span>
  </header>
}
const whitePanel='rounded-2xl border border-[#cbdfe2] bg-white'
const docBtn='inline-flex min-h-12 items-center gap-2 rounded-xl border border-[#6b7c88] bg-white px-3 py-2 text-sm font-bold text-[#142b32] active:bg-[#cfeaf1]'
function FlowPage() {
  return <><StudioHeading number="01" title="User Flows">Seven connected journeys. Each node opens an existing prototype state.</StudioHeading>
    <div className="mt-6 grid gap-4">{flows.map(([id,title,branches])=><article key={id} className={`${whitePanel} grid gap-4 p-5`}><h2 className={titleClass}>{id} · {title}</h2>{branches.map((steps,b)=><ol key={b} className="flex flex-wrap items-center gap-2">{steps.map(([scene,label],i)=><li className="flex items-center gap-2" key={`${scene}/${i}`}>{i>0&&<Icon name="chevron" size={16}/>}<a className={docBtn} href={`#05/${scene}`}>{label}</a></li>)}</ol>)}</article>)}</div>
  </>
}
function Evaluation() {
  return <div tabIndex={0} aria-label="Heuristic Evaluation" className={`${whitePanel} mt-6 max-w-full overflow-x-auto`}>
    <table className="w-full min-w-[640px] border-collapse text-left text-sm"><thead className="bg-[#e5f2f5]"><tr>{['Heuristic','Observation','Problem Found','Severity','Recommendation'].map(x=><th key={x} scope="col" className="border-b border-[#b8cdd1] p-3">{x}</th>)}</tr></thead><tbody>{heuristics.map(h=><tr key={h} className="border-b border-[#cbdfe2]"><th scope="row" className="w-1/4 p-3">{h}</th>{Array.from({length:4},(_,i)=><td key={i} className="min-w-20 border-s border-[#dbe6e8] p-3"/>)}</tr>)}</tbody></table>
    </div>
}

function desiredScene(page:string) {
  const hash=window.location.hash.split('/')[1]
  return hash&&compact.some(([id])=>id===hash)?hash:page==='05'?'onboarding':'home'
}
export default function ScreenStudio({page,mode,setMode}:{page:string;mode:Mode;setMode:(m:Mode)=>void}) {
  const [section,setSection]=useState(0)
  const [layout,setLayout]=useState('Compact')
  const rtlView=layout==='Urdu'
  const [frame,setFrame]=useState(()=>desiredScene(page))
  const [active,setActive]=useState(frame)
  const [serial,setSerial]=useState(0)
  const wide=page==='02'&&layout==='Medium', proto=page==='05'
  function load(id:string){
    setFrame(id);setActive(id);setSerial(n=>n+1)
    if(id==='settings-dark')setMode('Dark')
    else if(id==='settings-hc')setMode('High-contrast-outdoors')
    else if(id==='settings'&&page==='02'&&!wide&&!rtlView)setMode('Light')
  }
  useEffect(()=>{if(!proto)return;const jump=()=>{if(window.location.hash.startsWith('#05'))load(desiredScene(page))};window.addEventListener('hashchange',jump);return()=>window.removeEventListener('hashchange',jump)},[page])
  if(page==='01')return <FlowPage/>
  if(page==='06')return <Evaluation/>
  const flow=flows[section]
  const ordered=[...new Set([...flow[2].flatMap(branch=>branch.map(([id])=>id)),...compact.filter(([id])=>frameFlow(id)===section).map(([id])=>id)])]
  const frames=wide?medium:rtlView?rtl:ordered.map(id=>[id,named(id)])
  const frameName=wide||rtlView?frames.find(([id])=>id===active)?.[1]??named(active):named(active)
  return <>
    <StudioHeading number={page} title={proto?'Prototype':'Screens'}>{proto?'Start at Onboarding or Home. Android, audio and SOS actions are simulated.':'Existing screens grouped by flow, with the original Medium and Urdu versions.'}</StudioHeading>
    {!proto&&<div role="group" aria-label="Layout and script" className="my-4 flex flex-wrap gap-2">{['Compact','Medium','Urdu'].map((x,i)=><button key={x} className={`${docBtn} ${layout===x?'bg-[#0f5f73]! text-white!':''}`} aria-pressed={layout===x} onClick={()=>{setLayout(x);load(i===0?flow[2][0][0][0]:'home')}}>{['Compact · 360 dp','Medium · 600 dp','اردو · RTL'][i]}</button>)}</div>}
    {!proto&&!wide&&!rtlView&&<nav aria-label="Screen sections" className="my-4 flex flex-wrap gap-2">{flows.map(([id,title,branches],i)=><button key={id} aria-pressed={section===i} className={`${docBtn} ${section===i?'bg-[#0f5f73]! text-white!':''}`} onClick={()=>{setSection(i);load(branches[0][0][0])}}>{id} · {title}</button>)}</nav>}
    {proto&&<><nav aria-label="Prototype start points" className="my-4 flex flex-wrap gap-2"><button className={`${docBtn} bg-[#0f5f73]! text-white!`} onClick={()=>load('onboarding')}>Start at Onboarding</button><button className={docBtn} onClick={()=>load('home')}>Start at Home</button></nav><label className="mb-4 grid max-w-sm gap-1 text-sm font-bold">Jump to a state<select className="min-h-12 min-w-0 rounded-xl border border-[#6b7c88] bg-white p-2" value={frame} onChange={e=>load(e.target.value)}>{compact.map(([id])=><option key={id} value={id}>{named(id)}</option>)}</select></label></>}
    {!proto&&<nav aria-label="Frame index" className="mb-4 flex flex-wrap gap-2">{frames.map(([id,name])=><button key={id} aria-pressed={frame===id} className={`${docBtn} ${frame===id?'bg-[#e5f2f5]!':''}`} onClick={()=>load(id)}>{name}</button>)}</nav>}
    <div className="grid min-w-0 items-start gap-4">
      <div className="min-w-0 rounded-2xl border border-[#cbdfe2] bg-[#e8f0f2]">
        <header className="flex flex-wrap items-center justify-between gap-2 border-b border-[#cbdfe2] px-4 py-3"><div className="flex items-center gap-2"><span aria-hidden="true" className="size-2 rounded-full bg-[#1b6e3c]"/><h2 className="text-sm font-bold">{frameName}</h2></div><span className="rounded-md bg-white px-2 py-1 text-xs font-bold">{wide?'600':'360'} dp {rtlView?'· RTL':'· Android'}</span></header>
        <div className={`flex min-w-0 justify-center ${wide?'py-2':'p-2 sm:p-4'}`} style={{backgroundImage:'radial-gradient(#b8cdd1 1px, transparent 1px)',backgroundSize:'16px 16px'}}><Preview key={`${serial}/${rtlView}`} initial={frame} mode={mode} setMode={setMode} rtlMode={rtlView} wide={wide} onScene={setActive}/></div>
      </div>
    </div>
    {(wide||rtlView||proto)&&<section className={`${whitePanel} mt-4 p-4`}><h2 className="text-xl font-bold">{proto?'Prototype scope':'Responsive & RTL notes'}</h2><p className="mt-1 text-[#476169]">{proto?'State is local to this preview. Escape goes back or dismisses an overlay.':'The app bar and navigation rail stay anchored. The main pane grows, Sounds places list and detail side by side, and chips and cards wrap. Below the rail breakpoint, navigation reflows to a bottom bar and the Sounds panes stack. Urdu uses Noto Naskh Arabic, logical spacing and mirrored directional icons.'}</p></section>}
  </>
}
