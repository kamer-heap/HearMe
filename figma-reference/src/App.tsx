import { useEffect, useState, type CSSProperties, type ReactNode } from 'react'
import ScreenStudio from './ScreenStudio'

const paths: Record<string, string> = {
  ear:'M6 9a6 6 0 0 1 12 0c0 4-4 4-4 8a3 3 0 0 1-6 0 M9 9a3 3 0 1 1 5 2c-1 1-3 1-3 4',
  cover:'M5 3h11l3 3v15H5z M8 9h8 M8 13h8 M8 17h5', palette:'M12 3a9 9 0 1 0 0 18h2a2 2 0 0 0 1-4 1 1 0 0 1 1-2h2a3 3 0 0 0 3-3 9 9 0 0 0-9-9z M7 11h.01 M10 7h.01 M15 7h.01 M18 11h.01',
  grid:'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z', chevron:'m9 6 6 6-6 6', down:'m6 9 6 6 6-6', back:'m14 6-6 6 6 6 M8 12h12',
  bell:'M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9 M10 21h4', talk:'M21 11a8 8 0 0 1-8 8H4l2-4a8 8 0 1 1 15-4z M8 11h8 M8 14h5',
  sliders:'M4 6h16 M4 12h16 M4 18h16 M9 3v6 M15 9v6 M8 15v6', sos:'M12 3 2 20h20L12 3z M12 9v5 M12 17h.01', shield:'m12 3 8 3v5c0 5-3 8-8 10-5-2-8-5-8-10V6l8-3z m-3 9 2 2 4-4',
  fire:'M12 2c2 6 7 7 7 13a7 7 0 0 1-14 0c0-4 2-7 5-9-1 4 1 5 2 5 2-3 2-5 0-9z', bolt:'m13 2-8 12h6l-1 8 9-12h-6z', info:'M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0z M12 11v6 M12 7h.01', history:'M3 12a9 9 0 1 1 3 7 M3 6v6h6 M12 7v5l3 2', off:'M4 20 20 4 M5 7l3 3 M3 17h12 M18 13l3 4h-2 M7 7a5 5 0 0 1 8-3 M10 21h4',
  check:'m5 12 4 4L19 6', home:'m3 10 9-7 9 7v10h-6v-6H9v6H3z', sound:'M2 12h3l2-5 3 10 3-14 3 17 3-8h3', settings:'M4 5h16 M4 12h16 M4 19h16 M8 3v4 M15 10v4 M10 17v4', mic:'M9 5a3 3 0 0 1 6 0v7a3 3 0 0 1-6 0z M5 11v1a7 7 0 0 0 14 0v-1 M12 19v3', pause:'M9 5v14 M15 5v14', close:'m6 6 12 12 M18 6 6 18',
}
export function Icon({ name, size = 20, className = '' }: {name:string; size?:number; className?:string}) {
  return <svg className={`shrink-0 ${className}`} width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[name] ?? paths.info}/></svg>
}

const pages = [
  {id:'00', title:'Cover & Goals', icon:'cover'},
  {id:'01', title:'User Flows', icon:'sliders'},
  {id:'02', title:'Screens', icon:'sound'},
  {id:'03', title:'Design System', icon:'palette'},
  {id:'04', title:'Components', icon:'grid'},
  {id:'05', title:'Prototype', icon:'bolt'},
  {id:'06', title:'Heuristic Evaluation', icon:'shield'},
]
const goals = [
  {icon:'bell', title:'Never miss a critical sound', scenario:'A fire alarm goes off while I’m in another room.', success:'I can identify the fire alarm and its urgency from the alert without hearing it.'},
  {icon:'talk', title:'Talk with someone who does not sign', scenario:'I need to ask a pharmacist a question. They don’t sign.', success:'I can start captions in 2 taps or fewer and speak my typed reply aloud.'},
  {icon:'sliders', title:'Control which alerts happen and when', scenario:'I’m about to enter a class and need to pause alerts.', success:'I can pause alerts in 2 taps or fewer and see that they’re paused.'},
  {icon:'sos', title:'Call for help fast', scenario:'I need help and can’t make a voice call.', success:'I can send SOS in 3 taps or fewer.'},
  {icon:'shield', title:'Trust the app with privacy and customise it', scenario:'I want to know when my mic is on and change how alerts feel.', success:'I can tell whether the mic is active, find privacy settings and customise alerts.'},
]
const metrics = [
  ['Success rate','Share of people who complete each task without help.'],
  ['Completion time','Median time from the starting point to the intended outcome.'],
  ['Error rate','Share of attempts with a wrong action or a recovery step.'],
  ['Satisfaction','After each task, ask how easy it felt on a 1–5 scale.'],
  ['Navigation flow','Trace taps and backtracks; check the 2-tap and 3-tap targets.'],
]
const tones = {
  Light:['#0F5F73','#FFFFFF','#CFEAF1','#F7FAFB','#FFFFFF','#14212B','#6B7C88','#1B6E3C','#B3261E','#B3261E','#B45309','#2F4BC0','#5F6B73','#6B7C88'],
  Dark:['#99DDF0','#12242C','#234654','#101820','#1E2D37','#EAF4F8','#A4B4BE','#8ADCAC','#FFB4AB','#FFB4AB','#FFC388','#BFC8FF','#BBC8CE','#A4B4BE'],
  'High-contrast-outdoors':['#003746','#FFFFFF','#D6F3FF','#F7FCFF','#FFFFFF','#061018','#38444B','#004518','#790B07','#790B07','#693100','#12277A','#364149','#38444B'],
}
export type Mode = keyof typeof tones
const tokenNames = ['Primary','On-primary','Primary-container','Background','Surface','On-surface','Outline','Success','Error','Critical','High','Medium','Low','Off']
const cssNames = tokenNames.map(n => '--hm-' + n.toLowerCase())
const alertFills = ['#93000A','#7A3E00','#1F2F8F']
const onAlert = '#FFFFFF'
const darkBorderOpacity = 0.4
const darkCardBorder = 'border border-(--hm-card-outline)'
export function fullScreenFills(mode:Mode) { return mode==='High-contrast-outdoors'?tones[mode].slice(9,12):alertFills }
export const severity = [
  {name:'Critical', icon:'fire', detail:'3 long buzzes repeating', pattern:[20,20,20], sound:'Fire alarm'},
  {name:'High', icon:'bolt', detail:'2 buzzes x3', pattern:[12,12,12,12,12,12], sound:'Siren'},
  {name:'Medium', icon:'info', detail:'2 short taps', pattern:[6,6], sound:'Baby crying'},
  {name:'Low', icon:'history', detail:'Nothing, saved in History only', pattern:[], sound:'Doorbell'},
  {name:'Off', icon:'off', detail:'No alert', pattern:[], sound:'Doorbell'},
]
const spaces = [4,8,12,16,24,32,48]
const textStyles = [['Display',32,40],['Title',24,32],['Heading',20,28],['Body',16,24],['Label',14,20],['Caption',12,16]] as const
const rules = [
  'Touch targets are at least 48 dp, with at least 8 dp between targets.',
  'Use one primary action per screen, in the bottom thumb zone. Keep Back at the top left.',
  'Pair icons with labels. Show pressed feedback and keep system status visible.',
  'Confirm destructive actions or offer Undo. Every error says what happened and gives one fix button.',
  'Reveal details progressively. Use wrap, hug and fill so nothing clips at 200% text size.',
]
const eyebrow = 'text-xs font-bold uppercase tracking-[.17em]'
const panel = 'rounded-2xl border border-[#dbe6e8] bg-white'
const subtle = 'text-[#476169]'
function SectionIntro({tag,title,children}:{tag:string;title:string;children:ReactNode}) {
  return <header className="mb-7"><p className={`${eyebrow} mb-2 text-[#176477]`}>{tag}</p><h2 className="text-[28px] font-bold leading-tight tracking-[-.025em]">{title}</h2><div className={`mt-2 text-base ${subtle}`}>{children}</div></header>
}
function HeroArt() {
  return <svg role="img" aria-label="Illustrated ear surrounded by sound ripples" className="h-auto w-full max-w-[490px]" viewBox="0 0 490 352" fill="none">
    <defs>
      <pattern id="dot-grid" width="15" height="15" patternUnits="userSpaceOnUse"><circle cx="2" cy="2" r="1" fill="#79c8ca" fillOpacity=".24"/></pattern>
      <radialGradient id="ear-glow"><stop stopColor="#227584"/><stop offset="1" stopColor="#0b4654" stopOpacity="0"/></radialGradient>
      <linearGradient id="ear-line" x1="156" y1="85" x2="334" y2="286" gradientUnits="userSpaceOnUse"><stop stopColor="#d2fff0"/><stop offset="1" stopColor="#72dfcc"/></linearGradient>
    </defs>
    <ellipse cx="250" cy="175" rx="223" ry="175" fill="url(#ear-glow)"/>
    <rect x="42" y="26" width="416" height="300" fill="url(#dot-grid)" rx="32"/>
    {[63,93,125,154,178].map(r=><circle key={r} cx="247" cy="176" r={r} stroke="#91dbd1" strokeOpacity={r===125?.46:.26} strokeDasharray={r===154?'4 7':undefined}/>)}
    <path d="M39 176h29l9-14 10 28 11-38 11 49 9-25h25m209 0h18l9-25 10 39 10-25 8 11h39" stroke="#86dbd2" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" opacity=".8"/>
    <circle cx="247" cy="176" r="87" fill="#145362" stroke="#63b5b4" strokeOpacity=".65"/>
    <circle cx="247" cy="176" r="75" fill="#174f5a" stroke="#72babc" strokeOpacity=".28"/>
    <path d="M207 158c0-24 16-41 41-41 23 0 41 16 41 40 0 19-11 28-24 39-9 8-9 17-14 25-4 8-11 12-20 12-13 0-22-9-22-21m16-54c0-14 9-23 23-23 13 0 23 9 23 22 0 12-8 18-16 23-8 5-12 11-13 19m-18-28c9-3 18 3 19 10" stroke="url(#ear-line)" strokeWidth="5.5" strokeLinecap="round"/>
    <g transform="translate(353 66)"><circle r="22" fill="#205765" stroke="#70babb"/><path d="M7 3H-7c2-2 3-4 3-7a4 4 0 0 1 8 0c0 3 1 5 3 7z M-2 7h4" stroke="#bdf6e9" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round"/></g>
    <g transform="translate(134 260)"><circle r="24" fill="#205765" stroke="#70babb"/><path d="M8-6H-8v11h4l-2 4 6-4h8z M-4-2h8 M-4 1h5" stroke="#bdf6e9" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round"/></g>
    <circle cx="110" cy="97" r="4" fill="#9ce7cf"/><circle cx="363" cy="264" r="4" fill="#9ce7cf"/><circle cx="247" cy="22" r="3" fill="#9ce7cf"/>
    <path d="M402 112v14m-7-7h14M80 232v12m-6-6h12" stroke="#9ce7cf" strokeWidth="1.6" strokeLinecap="round"/>
  </svg>
}
function Cover() {
  return <>
    <section aria-label="HearMe / Cover" className="relative isolate grid overflow-hidden rounded-[26px] bg-[#0d414f] text-white lg:grid-cols-[1.08fr_1fr]">
      <div className="z-10 flex flex-col items-start px-7 py-9 sm:px-10 sm:py-11">
        <p className={`${eyebrow} inline-flex items-center gap-2 rounded-full border border-[#679a9e] bg-[#1b5260] px-3 py-1.5 text-[#c8f2e9]`}><i className="size-1.5 rounded-full bg-[#a6f0d1]"/> ANDROID ACCESSIBILITY</p>
        <h1 className="mt-5 text-[clamp(3rem,6vw,4.65rem)] font-bold leading-[.97] tracking-[-.055em]">HearMe</h1>
        <p className="mt-3 text-[clamp(1.35rem,2.5vw,2rem)] font-bold leading-tight tracking-[-.02em] text-[#b6eddf]">Important sounds, made visible.</p>
        <p className="mt-4 max-w-[38ch] text-[16px] leading-6 text-[#e0f2f3]">See the sounds that matter. Follow face-to-face conversations with captions, or type a reply and have it spoken aloud.</p>
        <ul aria-label="Platform specifications" className="mt-7 flex flex-wrap gap-2 text-sm font-bold text-[#e2f6f4]">{['Material 3','Android','360 × 800 dp'].map(x=><li key={x} className="rounded-lg border border-[#659098] px-2.5 py-1">{x}</li>)}</ul>
      </div>
      <div className="grid place-items-center bg-[radial-gradient(ellipse_at_center,#256473_0%,transparent_70%)] px-4 lg:pr-5"><HeroArt/></div>
    </section>
    <section aria-label="Design brief" className="mt-6 grid gap-4 lg:grid-cols-2">
      <article className={`${panel} flex items-start gap-4 p-5`}><span className="grid size-11 shrink-0 place-items-center rounded-xl bg-[#e8f4f6] text-[#0f5f73]"><Icon name="sound"/></span><div><p className={`${eyebrow} mb-1 text-[#176477]`}>THE PROBLEM</p><h2 className="text-xl font-bold leading-tight">Sound-only cues leave people out</h2><p className={`mt-2 text-base leading-6 ${subtle}`}>A doorbell, fire alarm, baby crying or siren can go unnoticed when sound is the only cue. HearMe pairs colour, icons and words with vibration and light.</p></div></article>
      <article className={`${panel} flex items-start gap-4 p-5`}><span className="grid size-11 shrink-0 place-items-center rounded-xl bg-[#e8f4f6] text-[#0f5f73]"><Icon name="ear"/></span><div><p className={`${eyebrow} mb-1 text-[#176477]`}>TARGET USERS</p><h2 className="text-xl font-bold leading-tight">Deaf and hard-of-hearing people</h2><p className={`mt-2 text-base leading-6 ${subtle}`}>People who rely on visual or tactile alerts, and who may use sign language, captions or typed replies in everyday conversations.</p></div></article>
    </section>
    <section aria-label="Goals / User goals" className="mt-11">
      <SectionIntro tag="01 / Goals" title="Top user goals">Five everyday needs, with a clear definition of success.</SectionIntro>
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">{goals.map((g,i)=><article className={`${panel} flex flex-col gap-3 p-5`} key={g.title}><div className="flex items-center justify-between"><span className="grid size-10 place-items-center rounded-xl bg-[#e8f4f6] text-[#0f5f73]"><Icon name={g.icon}/></span><span className={`${eyebrow} text-[#176477]`}>GOAL 0{i+1}</span></div><h3 className="text-xl font-bold leading-tight">{g.title}</h3><p className={`${subtle} leading-6`}><strong className="text-[#172b32]">Scenario: </strong>{g.scenario}</p><p className={`${subtle} mt-auto border-t border-[#dbe6e8] pt-3 leading-6`}><strong className="text-[#172b32]">Success: </strong>{g.success}</p></article>)}</div>
    </section>
    <section aria-label="Metrics / Usability" className="mt-11">
      <SectionIntro tag="02 / Evaluation" title="Usability metrics">What to measure in testing. These are targets, not test results.</SectionIntro>
      <div className={`${panel} divide-y divide-[#dbe6e8] px-5`}>{metrics.map(([title,description],i)=><div className="grid gap-1 py-4 sm:grid-cols-[2rem_12rem_1fr] sm:gap-3" key={title}><span className="text-sm font-bold text-[#176477]">0{i+1}</span><h3 className="font-bold">{title}</h3><p className={subtle}>{description}</p></div>)}</div>
      <div className="mt-4 rounded-xl border border-[#bbd8df] bg-[#e8f4f6] p-4"><strong>Recovery target: </strong>Every error states the cause and provides one fix button.</div>
    </section>
  </>
}

function relative(hex:string) {
  const channels = hex.slice(1).match(/../g)!.map(v=>parseInt(v,16)/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4)
  return .2126*channels[0]+.7152*channels[1]+.0722*channels[2]
}
function ratio(a:string,b:string) { const x=relative(a),y=relative(b); return (Math.max(x,y)+.05)/(Math.min(x,y)+.05) }
function mix(fg:string,bg:string,opacity:number) {
  return '#'+[1,3,5].map(i=>Math.round(parseInt(fg.slice(i,i+2),16)*opacity+parseInt(bg.slice(i,i+2),16)*(1-opacity)).toString(16).padStart(2,'0')).join('')
}
function contrastChecks(mode:Mode) {
  const c=tones[mode], textMin=mode==='High-contrast-outdoors'?7:4.5
  const pair=(fore:number,back:number,target=textMin)=>({label:`${tokenNames[fore]} / ${tokenNames[back]}`,value:ratio(c[fore],c[back]),target})
  return [
    pair(1,0),
    {...pair(1,8),label:'On-primary / Error (destructive button)'},
    ...[3,4].flatMap(bg=>[0,5,7,8,9,10,11,12].map(fg=>pair(fg,bg))),
    pair(5,2),
    ...[9,10,11,12].map(i=>({...pair(i,2),label:`${tokenNames[i]} / Primary-container (pressed severity selector)`})),
    {label:'Text field placeholder / Background',value:ratio(mode==='Dark'?c[5]:mix(c[5],c[3],.5),c[3]),target:textMin},
    {label:'Component search placeholder / White (documentation)',value:ratio(mix('#142B32','#FFFFFF',.5),'#FFFFFF'),target:4.5},
    ...fullScreenFills(mode).map((fill,i)=>({label:`White / ${tokenNames[i+9]} full-screen alert`,value:ratio(onAlert,fill),target:i===0?7:textMin})),
    ...[6,13].flatMap(i=>[3,4].map(bg=>({...pair(i,bg,3),label:`${tokenNames[i]} / ${tokenNames[bg]} (icons and control borders)`}))),
  ]
}
function Badge({children}:{children:ReactNode}) { return <span className={`${eyebrow} rounded-md bg-[#e6f2f4] px-2.5 py-1 text-[#16586a]`}>{children}</span> }
export function Pattern({item}:{item:typeof severity[number]}) {
  return <span className="inline-flex min-h-4 flex-wrap items-center gap-1" aria-hidden="true">{item.pattern.length ? item.pattern.map((width,i)=><i key={i} className="h-2 rounded-full bg-current" style={{width, marginInlineStart: item.name==='High' && i>0 && i%2===0?5:0}}/>) : <i className="w-9 border-t-2 border-dashed border-current"/>}{item.name==='Critical' && <span className="pl-1 text-sm leading-none">↻</span>}</span>
}
function System({mode,setMode}:{mode:Mode;setMode:(m:Mode)=>void}) {
  const [audit,setAudit]=useState(false)
  const [urdu,setUrdu]=useState(false)
  const colours=tones[mode], checks=contrastChecks(mode), fills=fullScreenFills(mode)
  return <>
    <PageTitle label="03 / Foundations" title="Design System">Material 3 foundations for alerts that are easy to see, read and understand.</PageTitle>
    <section className="mt-9" aria-label="Colour / Semantic tokens">
      <SectionIntro tag="01 / Variables" title="Colour modes">Use semantic roles rather than hard-coded colours. Outline and Off are not text colours.</SectionIntro>
      <div role="group" aria-label="Colour mode" className="mb-4 flex flex-wrap gap-2">{(Object.keys(tones) as Mode[]).map(m=><button key={m} aria-pressed={mode===m} onClick={()=>setMode(m)} className={`min-h-12 rounded-xl border px-4 text-sm font-bold active:scale-[.98] ${mode===m?'border-[#0f5f73] bg-[#0f5f73] text-white':'border-[#6b7c88] bg-white'}`}>{m}</button>)}</div>
      <div className="grid gap-3 rounded-2xl p-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4" style={{background:'var(--hm-background)',color:'var(--hm-on-surface)',border:'1px solid var(--hm-outline)'}}>{tokenNames.map((name,i)=><div key={name} className="flex min-w-0 items-center gap-3 rounded-xl border p-3" style={{background:'var(--hm-surface)',borderColor:'var(--hm-card-outline)'}}><span className="size-9 shrink-0 rounded-lg border" style={{background:colours[i],borderColor:'var(--hm-outline)'}}/><div className="min-w-0"><p className="font-bold break-words">{name}</p><p className="text-sm">{colours[i]}</p></div></div>)}</div>
      {mode==='Dark'&&<p className={`mt-3 text-sm ${subtle}`}>Cards and list items use a 1 px Outline at 40% opacity for separation. Use full-strength Outline when a control needs a visible boundary. Keep #FFB4AB for small labels, pills and icons, never a full-screen fill.</p>}
      <div className={`${panel} mt-4 px-4`}><button className="flex min-h-12 w-full items-center justify-between gap-3 text-left font-bold" aria-expanded={audit} onClick={()=>setAudit(!audit)}><span>Contrast audit · {checks.filter(c=>c.value>=c.target).length}/{checks.length} role checks pass</span><Icon name={audit?'down':'chevron'}/></button>{audit&&<ul className="divide-y divide-[#dbe6e8] pb-3">{checks.map(c=><li key={c.label} className="flex flex-wrap justify-between gap-x-4 py-2 text-sm"><span>{c.label}</span><strong>{c.value.toFixed(2)}:1 · {c.value>=c.target?'Pass':'Fail'} ({c.target}:1 min.)</strong></li>)}</ul>}</div>
    </section>
    <section className="mt-11" aria-label="Severity / Alert cues">
      <SectionIntro tag="02 / Alert language" title="Severity is never colour alone">Combine colour, a unique icon, a word and a “feels like” pattern. Low is saved in History only; Off does not alert.</SectionIntro>
      <div className={`${panel} divide-y divide-[#dbe6e8] px-4`} style={{background:'var(--hm-surface)',color:'var(--hm-on-surface)'}}>{severity.map(s=><div className="grid items-center gap-2 py-3 sm:grid-cols-[10rem_9rem_1fr]" key={s.name}><span className="flex items-center gap-2 font-bold"><span style={{color:`var(--hm-${s.name.toLowerCase()})`}}><Icon name={s.icon}/></span><span>{s.name}</span></span><span style={{color:`var(--hm-${s.name.toLowerCase()})`}}><Pattern item={s}/></span><span>{s.detail}</span></div>)}</div>
      <div className="mt-6">
        <h3 className="text-xl font-bold">Full-screen alert colours</h3>
        <p className={`mt-1 ${subtle}`}>Use a dedicated fill, with white text and icons (#FFFFFF). These fills are separate from severity accents.</p>
        <div className="mt-3 grid gap-3 sm:grid-cols-3">{fills.map((fill,i)=>{
          const item=severity[i]
          return <article key={item.name} className="grid content-start gap-2 rounded-xl p-4" style={{background:fill,color:onAlert}}>
            <p className="flex items-center gap-2 text-sm font-bold"><Icon name={item.icon}/>{item.name}</p>
            <h4 className="text-xl font-bold">{item.sound}</h4>
            <Pattern item={item}/><p className="text-sm">{item.detail}</p>
            <p className="mt-1 border-t border-current pt-2 text-sm">{fill} · {ratio(onAlert,fill).toFixed(2)}:1</p>
          </article>
        })}</div>
      </div>
    </section>
    <section className="mt-11" aria-label="Type / Text styles">
      <SectionIntro tag="03 / Type" title="Typography">Atkinson Hyperlegible for Latin. Noto Naskh Arabic for Urdu. Body starts at 16 dp.</SectionIntro>
      <div className={`${panel} divide-y divide-[#dbe6e8] px-4 sm:px-5`}><div className="flex flex-wrap gap-2 py-3" role="group" aria-label="Typography script">{['Latin','Urdu'].map((s,i)=><button key={s} className={`min-h-12 rounded-xl border border-[#6b7c88] px-4 text-sm font-bold ${urdu===Boolean(i)?'bg-[#0f5f73] text-white':'bg-white'}`} aria-pressed={urdu===Boolean(i)} onClick={()=>setUrdu(Boolean(i))}>{s}</button>)}</div>{textStyles.map(([s,size,line])=><div className="grid gap-2 py-4 sm:grid-cols-[12rem_1fr] sm:items-center" key={s}><p className="text-sm font-bold">Text/{s} <span className={subtle}>· {size}/{line}</span></p><p lang={urdu?'ur':'en'} dir={urdu?'rtl':'ltr'} className={urdu?'font-urdu text-right':''} style={{fontSize:`${size/16}rem`,lineHeight:`${line/size}`,fontWeight:s==='Label'?500:size>=20?700:400}}>{urdu?'اہم آوازوں کو دیکھیں':'See the sounds that matter.'}</p></div>)}</div>
    </section>
    <section className="mt-11" aria-label="Layout / Grid and spacing">
      <SectionIntro tag="04 / Layout" title="Spacing, grids & constraints">Use the 8-point scale with 4 dp and 12 dp half-step options.</SectionIntro>
      <div className={`${panel} flex flex-wrap gap-3 p-4`}>{spaces.map(s=><div key={s} className="grid gap-2 rounded-xl bg-[#e8f4f6] p-3 text-sm font-bold"><span>Space/{s}</span><i className="h-2 rounded bg-[#0f5f73]" style={{width:`var(--space-${s})`}}/></div>)}</div>
      <div className="mt-4 grid gap-4 xl:grid-cols-2">{[[360,4],[600,8]].map(([w,c])=><article key={w} className={`${panel} p-4`}><h3 className="text-xl font-bold">{w===360?'Compact':'Medium'} / {w} dp</h3><p className={`mt-1 ${subtle}`}>{c} columns · 16 dp margin · 16 dp gutter</p><div className="mt-4 w-full rounded-xl border border-[#6b7c88] bg-[#f1f8fa] p-4" style={{maxWidth:w}}><div className="grid gap-4" style={{gridTemplateColumns:`repeat(${c},minmax(0,1fr))`}}>{Array.from({length:c},(_,i)=><i key={i} className="h-20 rounded border border-[#91b5bd] bg-[#cfeaf1]"/>)}</div></div></article>)}</div>
      <div className={`${panel} mt-4 p-5`}><h3 className="text-xl font-bold">Auto Layout & screen rules</h3><p className={`mt-2 ${subtle}`}>Use Auto Layout on cards, lists, forms, buttons and screens. Use Fill for containers and text columns, Hug for height and label width, and fixed icon sizes. Pin Back top-left and the action region to the bottom; let content scroll without hiding the status.</p><ul className={`mt-3 grid list-disc gap-2 pl-5 ${subtle}`}>{rules.map(r=><li key={r}>{r}</li>)}</ul></div>
    </section>
  </>
}

const components = [
  ['Button','Primary,Tonal,Outlined,Destructive,Text','Default,Pressed,Disabled,Loading','Label · Leading icon','Feedback','Pressed and loading states show that the action was received.'],
  ['Switch','Off,On,Disabled','','Label · Checked','User control','The label and state make changes easy to see and reverse.'],
  ['Status Hero Card','Listening,Starting,Paused,Off,Error','','Status · Detail · Fix action','Visibility of system status','Show whether alerts are running. An error names the cause and offers one fix.'],
  ['Mode Chip','Home,Road,Class,Hospital','Selected,Unselected','Mode · Selected','Recognition rather than recall','Named settings make the active context recognisable.'],
  ['Alert Card','Critical,High,Medium,Low','Default,Muted','Sound · Severity · Muted','Redundant coding','The icon, word and pattern communicate priority without colour.'],
  ['Sound Row','Enabled,Off','','Sound · Severity · Enabled','Consistency and standards','Keep sound, priority and control in predictable positions.'],
  ['Severity Selector','Critical,High,Medium,Low,Off','','Selected severity','Error prevention','Preview what each level feels like before choosing it.'],
  ['Slider','Default,Disabled','','Label · Value','Direct manipulation','The value updates as the thumb moves and can be adjusted with the keyboard.'],
  ['Mic Level Meter','Active,Off','','Level · Status','Visibility of system status','Pair a bar with words and a value rather than requiring sound.'],
  ['Text Field','Default,Focus,Error,Disabled','','Label · Value · Error cause · Fix action','Error recovery','Retain the input and offer a specific fix next to the error.'],
  ['Top App Bar','Back,Root','','Title · Back visible','Consistency and standards','Keep Back at the top left with a visible label.'],
  ['Bottom Navigation','Home,Sounds,Talk,Settings','','Selected destination','Recognition rather than recall','Show icons and names for all four destinations, including the active one.'],
  ['Dialog','Confirmation','','Title · Message · Confirm label','Error prevention','Ask for confirmation before deleting History.'],
  ['Bottom Sheet','Default','','Title · Content · Close label','Progressive disclosure','Show details in context and leave an obvious way to close them.'],
  ['Snackbar with Undo','Visible,Restored','','Message · Undo label','User control and freedom','Undo reverses an accidental change.'],
  ['Banner','Info,Warning,Error','','Title · Detail · Fix action','Error recovery','Describe the cause in plain language and give one fix.'],
  ['List Item','Default,Pressed','','Title · Detail · Trailing icon','Consistency and standards','A stable reading order and pressed feedback show what can be opened.'],
  ['Empty State','History empty','','Title · Description','Visibility of system status','Explain why there’s nothing to show and what will appear here.'],
  ['Accordion','Collapsed,Expanded','','Title · Expanded · Content','Progressive disclosure','Keep the overview easy to scan and details available on demand.'],
  ['Caption Bubble','Me,Other person,Low confidence','','Speaker · Caption · Confidence','Recognition rather than recall','Name the speaker and mark uncertain words without relying on colour.'],
]
const demoButton='inline-flex min-h-12 min-w-12 items-center justify-center gap-2 rounded-full border px-4 py-2 text-center text-sm font-bold active:scale-[.97] disabled:cursor-not-allowed'
const primary=`${demoButton} border-transparent bg-(--hm-primary) text-(--hm-on-primary)`
const outlined=`${demoButton} border-(--hm-outline) text-(--hm-on-surface)`
function Demo({name,variant,state,mode}:{name:string;variant:string;state:string;mode:Mode}) {
  const [toggle,setToggle]=useState(variant==='On'||variant==='Enabled')
  const [value,setValue]=useState(55)
  const [text,setText]=useState('')
  const [reset,setReset]=useState(false)
  const [message,setMessage]=useState('')
  const selected=severity.find(x=>x.name===variant)??severity[2]
  const color=`var(--hm-${selected.name.toLowerCase()})`
  const dark=mode==='Dark'
  const cardSurface=dark?`${darkCardBorder} bg-(--hm-surface)`:'border border-(--hm-outline)'
  const ref=(el: HTMLDialogElement|null)=>{ if(el && message==='Open' && !el.open) el.showModal() }
  const switchControl=(label:string)=><button role="switch" aria-checked={toggle} disabled={variant==='Disabled'} onClick={()=>setToggle(!toggle)} className="inline-flex min-h-12 items-center gap-3 rounded-xl px-2 text-left font-bold disabled:border disabled:border-dashed"><span className={`flex h-8 w-13 shrink-0 items-center rounded-full border-2 border-(--hm-outline) px-1 ${toggle?'justify-end bg-(--hm-primary)':'justify-start bg-(--hm-primary-container)'}`}><span className={`size-5 rounded-full ${toggle?'bg-(--hm-on-primary)':'bg-(--hm-on-surface)'}`}/></span>{label} · {toggle?'On':'Off'}</button>
  switch(name) {
    case 'Button': {
      const style:CSSProperties = variant==='Primary'?{background:'var(--hm-primary)',color:'var(--hm-on-primary)'}:variant==='Tonal'?{background:'var(--hm-primary-container)'}:variant==='Destructive'?{background:'var(--hm-error)',color:'var(--hm-on-primary)'}:variant==='Outlined'?{borderColor:'var(--hm-outline)'}:{color:'var(--hm-primary)' }
      if(state==='Disabled') Object.assign(style,{background:'transparent',color:'var(--hm-on-surface)',borderColor:'var(--hm-outline)',borderStyle:'dashed'})
      if(state==='Pressed') style.boxShadow='inset 0 0 0 3px currentColor'
      return <><button style={style} className={`${demoButton} border-transparent`} disabled={state==='Disabled'||state==='Loading'} aria-busy={state==='Loading'} onClick={()=>setMessage(variant==='Destructive'?'Open':'Action selected')}>{state==='Loading'?'Loading…':variant==='Destructive'?'Clear History':'Continue'}</button>{message==='Open'?<dialog ref={ref} onClose={()=>setMessage('')} className="m-auto max-w-[calc(100%-2rem)] rounded-2xl bg-(--hm-surface) p-5 text-(--hm-on-surface) backdrop:bg-black/50"><h4 className="text-xl font-bold">Clear History?</h4><form method="dialog" className="mt-4 flex flex-wrap gap-2"><button className={outlined}>Cancel</button><button className={primary} onClick={()=>setReset(true)}>Clear History</button></form></dialog>:null}{(reset||message==='Action selected')&&<p role="status" className="mt-2 text-sm">{reset?'Sample History cleared.':message}</p>}</>
    }
    case 'Switch': return switchControl('Vibration')
    case 'Status Hero Card': {
      const current=reset?'Listening':variant
      const details:Record<string,string>={Listening:'Sound alerts are on.',Starting:'Getting sound alerts ready.',Paused:'Sound alerts are paused.',Off:'Sound alerts are off.',Error:'Sound alerts stopped because mic access is off.'}
      return <div role="status" className={`w-full rounded-2xl bg-(--hm-primary-container) p-4 ${dark?darkCardBorder:''}`}><div className="flex items-center gap-2 text-xl font-bold"><Icon name={current==='Error'?'sos':current==='Paused'?'pause':current==='Off'?'off':'sound'}/>{current}</div><p className="mt-1">{details[current]}</p>{current==='Error'&&<button className={`${primary} mt-3`} onClick={()=>setReset(true)}>Allow mic access</button>}</div>
    }
    case 'Mode Chip': return <button className={((state==='Selected')!==toggle)?primary:outlined} aria-pressed={(state==='Selected')!==toggle} onClick={()=>setToggle(!toggle)}><Icon name={(state==='Selected')!==toggle?'check':variant==='Home'?'home':'settings'}/>{variant}</button>
    case 'Alert Card': case 'Severity Selector': {
      const body=<><span className="flex items-center gap-2 font-bold"><Icon name={selected.icon} className="shrink-0"/>{selected.name}{state==='Muted'?' · Muted':''}</span><Pattern item={selected}/><span className="text-sm text-(--hm-on-surface)">{selected.detail}</span></>
      return name==='Alert Card'?<div className={`grid w-full gap-2 rounded-xl p-4 ${cardSurface}`}><strong>{selected.sound}</strong><div className="grid gap-2" style={{color}}>{body}</div></div>:<button aria-pressed={toggle} onClick={()=>setToggle(!toggle)} className="grid min-h-12 w-full gap-2 rounded-xl border border-(--hm-outline) p-3 text-left active:bg-(--hm-primary-container)" style={{color:selected.name==='Off'?'var(--hm-on-surface)':color}}>{body}{toggle&&<span className="flex items-center gap-2 text-sm text-(--hm-on-surface)"><Icon name="check" size={16}/>Selected</span>}</button>
    }
    case 'Sound Row': return <div className={`flex w-full flex-wrap items-center justify-between gap-2 ${dark?`${cardSurface} rounded-xl p-3`:''}`}><div><strong>Doorbell</strong><p>{toggle?'Medium':'Off'}</p></div>{switchControl('Doorbell alerts')}</div>
    case 'Slider': return <label className="grid w-full font-bold">Vibration intensity · {value}%<input className="h-12 w-full accent-(--hm-primary)" type="range" value={value} disabled={variant==='Disabled'} onChange={e=>setValue(+e.target.value)}/></label>
    case 'Mic Level Meter': return <div className="grid w-full gap-2"><label className="font-bold">Mic level · {variant==='Off'?'Off':'55% (sample)'}</label><meter className="h-4 w-full" aria-label="Sample microphone level" min={0} max={100} value={variant==='Off'?0:55}/></div>
    case 'Text Field': return <div className="grid w-full gap-2"><label className="grid gap-2 font-bold">Type a reply<input aria-invalid={variant==='Error'&&!reset} value={text} onChange={e=>setText(e.target.value)} disabled={variant==='Disabled'} className={`min-h-12 w-full rounded-lg border px-3 font-normal ${dark?'placeholder:text-(--hm-on-surface)':''} ${variant==='Focus'?'border-2 border-(--hm-primary)':variant==='Error'&&!reset?'border-(--hm-error)':'border-(--hm-outline)'}`} placeholder="Type here"/></label>{variant==='Error'&&!reset&&<><p className="text-sm text-(--hm-error)">There’s no text to speak.</p><button className={`${outlined} justify-self-start`} onClick={e=>{setReset(true);e.currentTarget.parentElement?.querySelector('input')?.focus()}}>Type a reply</button></>}</div>
    case 'Top App Bar': return <div className="flex w-full flex-wrap items-center gap-2">{variant==='Back'&&<button className={outlined} onClick={()=>setToggle(!toggle)}><Icon name="back"/>Back</button>}<strong className="text-xl">{toggle||variant==='Root'?'Settings':'Privacy'}</strong></div>
    case 'Bottom Navigation': return <div className="grid w-full grid-cols-2 gap-2 sm:grid-cols-4" role="group" aria-label="Bottom Navigation example">{['Home','Sounds','Talk','Settings'].map((label,i)=><button className={`flex min-h-12 flex-col items-center justify-center gap-1 rounded-xl border border-transparent p-2 text-sm font-bold active:border-current ${label===(message||variant)?'bg-(--hm-primary-container)':''}`} aria-pressed={label===(message||variant)} key={label} onClick={()=>setMessage(label)}><Icon name={['home','sound','talk','settings'][i]}/>{label}</button>)}</div>
    case 'Dialog': case 'Bottom Sheet': return <><button className={outlined} onClick={()=>setMessage('Open')}>{name==='Dialog'?'Clear History':'View alert details'}</button><dialog ref={ref} onClose={()=>setMessage('')} aria-label={name==='Dialog'?'Clear History?':'Alert details'} className={`fixed inset-x-0 ${name==='Dialog'?'m-auto':'bottom-0 mx-auto mt-auto'} w-xl max-w-[calc(100%-2rem)] rounded-2xl bg-(--hm-surface) p-6 text-(--hm-on-surface) backdrop:bg-black/50`}><h4 className="text-xl font-bold">{name==='Dialog'?'Clear History?':'Alert details'}</h4><p className="mt-2">{name==='Dialog'?'This removes sounds saved in History.':'Fire alarm · Critical · 3 long buzzes repeating'}</p><form method="dialog" className="mt-4 flex flex-wrap gap-2"><button className={outlined}>{name==='Dialog'?'Cancel':'Close'}</button>{name==='Dialog'&&<button className={primary} onClick={()=>setReset(true)}>Clear History</button>}</form></dialog>{reset&&<p role="status" className="mt-2">Sample History cleared.</p>}</>
    case 'Snackbar with Undo': return <div className="flex w-full flex-wrap items-center justify-between gap-2 rounded-xl bg-(--hm-primary-container) px-4 py-2"><span role="status">{reset||variant==='Restored'?'Doorbell alerts on.':'Doorbell alerts off.'}</span>{!reset&&variant!=='Restored'&&<button className={outlined} onClick={()=>setReset(true)}>Undo</button>}</div>
    case 'Banner': return <div className="grid w-full gap-2 rounded-xl border border-(--hm-outline) p-4"><strong className="flex items-center gap-2"><Icon name={reset||variant==='Info'?'info':'sos'}/>{reset?'Listening':variant==='Error'?'Mic access is off':variant==='Warning'?'Alerts are paused':'Low alerts go to History'}</strong><p>{reset?'Sound alerts are on.':variant==='Error'?'HearMe can’t listen because mic access is off.':variant==='Warning'?'You won’t get sound alerts while they’re paused.':'Low alerts don’t vibrate.'}</p>{!reset&&variant==='Error'&&<button onClick={()=>setReset(true)} className={`${primary} justify-self-start`}>Allow mic access</button>}</div>
    case 'List Item': return <div className="w-full"><button aria-expanded={toggle} className={`flex min-h-12 w-full items-center justify-between gap-2 rounded-xl border p-3 text-left active:bg-(--hm-primary-container) ${dark?'border-(--hm-card-outline)':'border-(--hm-outline)'} ${variant==='Pressed'?'bg-(--hm-primary-container)':dark?'bg-(--hm-surface)':''}`} onClick={()=>setToggle(!toggle)}><span><strong>History</strong><br/>Sounds you’ve saved</span><Icon name={toggle?'down':'chevron'}/></button>{toggle&&<p className="p-3">No sounds saved yet.</p>}</div>
    case 'Empty State': return <div className="w-full rounded-xl border border-(--hm-outline) p-4 text-center"><Icon name="history" className="mx-auto mb-2"/><strong>No sounds saved yet</strong><p>Sounds saved in History will appear here.</p></div>
    case 'Accordion': return <details className="w-full rounded-xl border border-(--hm-outline) px-3" open={variant==='Expanded'}><summary className="min-h-12 cursor-pointer py-3 font-bold">How alerts feel</summary><p className="pb-3">Critical alerts use 3 long buzzes repeating.</p></details>
    case 'Caption Bubble': return <div className={`${variant==='Me'?'bg-(--hm-primary-container)':'border border-(--hm-outline)'} w-full rounded-2xl p-4`}><strong className="text-sm">{variant==='Low confidence'?'Other person · Low confidence':variant}</strong><p className="mt-1">{variant==='Low confidence'?'Meet at [unclear] today.':variant==='Me'?'Can we meet at two?':'Yes, two works for me.'}</p></div>
    default:return null
  }
}
function Specimen({item,index,mode}:{item:string[];index:number;mode:Mode}) {
  const [variant,setVariant]=useState(item[1].split(',')[0])
  const [state,setState]=useState(item[2].split(',')[0])
  return <article className={`${panel} min-w-0 p-4 sm:p-5`} aria-label={item[0]}>
    <div className="flex flex-wrap items-center justify-between gap-2"><h3 className="text-xl font-bold">{item[0]}</h3><Badge>{String(index+1).padStart(2,'0')}</Badge></div>
    <div className="mt-4 flex flex-wrap gap-2">{[[item[1],variant,setVariant,'Variant'],[item[2],state,setState,'State']].map(([options,current,change,label])=>options&&<label key={String(label)} className="min-w-0 flex-1 text-sm font-bold">{String(label)}<select value={String(current)} onChange={e=>(change as (x:string)=>void)(e.target.value)} className="mt-1 min-h-12 w-full rounded-lg border border-[#6b7c88] bg-white px-2">{String(options).split(',').map(x=><option key={x}>{x}</option>)}</select></label>)}</div>
    <div className="mt-4 grid min-h-28 content-center justify-items-start rounded-xl border border-(--hm-outline) bg-(--hm-background) p-3 text-(--hm-on-surface)"><Demo key={`${variant}/${state}`} name={item[0]} variant={variant} state={state} mode={mode}/></div>
    <p className={`mt-3 text-sm ${subtle}`}><strong>Properties:</strong> {item[3]}</p>
    <div className="mt-3 rounded-lg bg-[#e8f4f6] px-3 py-2 text-sm leading-5"><strong>Design rationale · {item[4]}</strong><p className="mt-1">{item[5]}</p></div>
  </article>
}
function Library({mode,setMode}:{mode:Mode;setMode:(m:Mode)=>void}) {
  const [search,setSearch]=useState('')
  const filtered=components.map((item,index)=>({item,index})).filter(({item})=>item[0].toLowerCase().includes(search.trim().toLowerCase()))
  return <><PageTitle label="04 / Component library" title="Components">Explore Material 3 variants, states and properties. All examples use sample data, not live alerts or device access.</PageTitle>
    <div className="my-6 flex flex-wrap items-end gap-3"><label className="min-w-0 flex-1 basis-52 text-sm font-bold">Find a component<input className="mt-1 block min-h-12 w-full rounded-xl border border-[#6b7c88] bg-white px-4 font-normal" value={search} onChange={e=>setSearch(e.target.value)} placeholder="Search components"/></label><label className="min-w-0 text-sm font-bold">Preview mode<select className="mt-1 block min-h-12 max-w-full rounded-xl border border-[#6b7c88] bg-white px-3" value={mode} onChange={e=>setMode(e.target.value as Mode)}>{Object.keys(tones).map(m=><option key={m}>{m}</option>)}</select></label></div>
    <p className={`mb-3 text-sm ${subtle}`} role="status">{filtered.length} of {components.length} components</p>
    {filtered.length?<div className="grid gap-4 lg:grid-cols-2">{filtered.map(({item,index})=><Specimen key={item[0]} item={item} index={index} mode={mode}/>)}</div>:<div className={`${panel} p-5`}><p>No component matches that search.</p><button className="mt-2 min-h-12 rounded-xl bg-[#0f5f73] px-4 font-bold text-white" onClick={()=>setSearch('')}>Clear search</button></div>}
  </>
}
function PageTitle({label,title,children}:{label:string;title:string;children:ReactNode}) {
  return <header className="rounded-[26px] bg-[#0d414f] px-7 py-9 text-white sm:px-10"><p className={`${eyebrow} text-[#b6eddf]`}>{label}</p><h1 className="mt-2 text-4xl font-bold leading-tight tracking-[-.04em] sm:text-5xl">{title}</h1><p className="mt-3 max-w-[55ch] text-lg text-[#e0f2f3]">{children}</p></header>
}
function currentPage() {return pages.find(p=>p.id===window.location.hash.slice(1).split('/')[0])?.id??'02'}
export default function App() {
  const [page,setPage]=useState(currentPage)
  const [mode,setMode]=useState<Mode>('Light')
  useEffect(()=>{const update=()=>{setPage(currentPage());window.scrollTo(0,0);requestAnimationFrame(()=>document.getElementById('main-content')?.focus({preventScroll:true}))}; window.addEventListener('hashchange',update); return ()=>window.removeEventListener('hashchange',update)},[])
  useEffect(()=>{document.title=`HearMe / ${pages.find(p=>p.id===page)?.title}`},[page])
  const vars=Object.fromEntries([...cssNames.map((n,i)=>[n,tones[mode][i]]),...spaces.map(s=>[`--space-${s}`,`${s/16}rem`]),['--hm-card-outline',mode==='Dark'?`color-mix(in srgb, var(--hm-outline) ${darkBorderOpacity*100}%, transparent)`:'var(--hm-outline)']]) as CSSProperties
  const active=pages.find(p=>p.id===page)!
  return <div className="min-h-screen bg-[#f4f8f9] text-[#142b32] md:pl-[230px] xl:pl-[250px]" style={vars}>
    <aside className="z-10 flex flex-col border-b border-[#dbe6e8] bg-white md:fixed md:inset-y-0 md:left-0 md:w-[230px] md:overflow-y-auto md:border-r md:border-b-0 xl:w-[250px]">
      <a href="#00" className="mx-4 my-4 flex min-h-12 items-center gap-3 rounded-xl md:mx-6 md:my-7"><span className="grid size-11 shrink-0 place-items-center rounded-[13px] bg-[#0f5f73] text-white"><Icon name="ear" size={26}/></span><span><strong className="block text-[23px] leading-none tracking-tight">HearMe</strong><span className="mt-1 block text-sm text-[#476169]">Design documentation</span></span></a>
      <nav aria-label="Documentation pages" className="px-3.5 pb-3 md:pt-5"><p className={`${eyebrow} mb-3 pl-2 text-[#476169]`}>PAGES</p><ul className="flex flex-wrap gap-2 md:flex-col">{pages.map(p=><li key={p.id}><a href={`#${p.id}`} aria-current={page===p.id?'page':undefined} className={`flex min-h-12 min-w-0 items-center gap-2 rounded-xl border px-2.5 text-sm active:scale-[.98] ${page===p.id?'border-[#bbdce4] bg-[#e5f2f5] font-bold text-[#144f60]':'border-transparent text-[#37515a] hover:bg-[#f0f6f7]'}`}><Icon name={p.icon} size={18}/><span className="text-xs font-bold">{p.id}</span><span>{p.title}</span>{page===p.id&&<i className="ml-auto hidden size-1.5 shrink-0 rounded-full bg-[#0f5f73] md:block"/>}</a></li>)}</ul></nav>
      <div className="mx-5 mb-5 mt-auto hidden items-center gap-3 rounded-xl border border-[#dbe6e8] bg-[#f4f8f9] p-3 md:flex"><span className="grid size-8 shrink-0 place-items-center rounded-lg bg-[#e5f2f5] text-[#0f5f73]"><Icon name="shield" size={17}/></span><div><p className="text-sm font-bold">Design foundations</p><p className="text-sm text-[#476169]">Material 3 · Android</p></div></div>
    </aside>
    <header className="border-b border-[#dbe6e8] bg-white"><div className="mx-auto flex min-h-16 max-w-[1440px] flex-wrap items-center justify-between gap-x-4 gap-y-2 px-4 py-2 sm:px-8 xl:px-11"><div className="flex flex-wrap items-center gap-2 text-sm"><span className={subtle}>Design documentation</span><Icon name="chevron" size={14}/><span className="font-bold">{active.id} {active.title}</span></div><Badge>DESIGN FOUNDATIONS</Badge></div></header>
    <main id="main-content" tabIndex={-1} className="mx-auto max-w-[1440px] px-4 py-6 outline-none sm:px-8 sm:py-8 xl:px-11">
      {page==='00'?<Cover/>:page==='03'?<System mode={mode} setMode={setMode}/>:page==='04'?<Library mode={mode} setMode={setMode}/>:<ScreenStudio key={page} page={page} mode={mode} setMode={setMode}/>}
      <footer className={`mt-12 flex flex-wrap justify-between gap-2 border-t border-[#dbe6e8] py-5 text-sm ${subtle}`}><span>HearMe · Design documentation</span><span>Material 3 for Android</span></footer>
    </main>
  </div>
}
