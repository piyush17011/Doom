import {useEffect,useState} from 'react';
import {View,Text,Pressable,TextInput,Alert,ScrollView,PermissionsAndroid} from 'react-native';
import {requireNativeModule} from 'expo';
import {calc} from './calc';
const N=requireNativeModule('Doomed');
const APPS={'com.instagram.android':'Instagram','com.google.android.youtube':'YouTube','com.facebook.katana':'Facebook','com.snapchat.android':'Snapchat','com.twitter.android':'X','com.reddit.frontpage':'Reddit'};
const GOALS=['Better sleep','Focus for study or work','Time with people','A hobby or new skill','A calmer mind'];
const T=[{bg:'#EEF3E8',card:'#FFFFFF',text:'#1F3A2A',accent:'#2F6B45',on:'#FFFFFF'},{bg:'#000000',card:'#1A1A1A',text:'#FFFFFF',accent:'#FFFFFF',on:'#000000'}];

export default function App(){
  const [s,setS]=useState(()=>N.status());
  const [edit,setEdit]=useState(!s.setUp);
  const [age,setAge]=useState(s.age),[hours,setHours]=useState(s.hours),[limit,setLimit]=useState(s.limit),[apps,setApps]=useState(s.apps),[dark,setDark]=useState(s.dark);
  const [page,setPage]=useState(0),[goal,setGoal]=useState(s.goal),[hard,setHard]=useState(s.hard),[session,setSession]=useState(s.session),[after,setAfter]=useState(s.after),[lockMin,setLockMin]=useState(s.lockMin),[old,setOld]=useState(''),[pin,setPin]=useState('');
  useEffect(()=>{const i=setInterval(()=>setS(N.status()),2000);return()=>clearInterval(i)},[]);
  const c=T[dark?1:0],r=calc(age,hours,limit);
  const txt=(v,size=16)=><Text style={{color:c.text,fontSize:size,marginVertical:6}}>{v}</Text>;
  const btn=(label,onPress,on=true)=><Pressable accessibilityRole="button" onPress={onPress} style={{minHeight:52,borderRadius:26,justifyContent:'center',alignItems:'center',marginVertical:5,paddingHorizontal:20,backgroundColor:on?c.accent:c.card}}><Text style={{color:on?c.on:c.text,fontSize:16}}>{label}</Text></Pressable>;
  const step=(label,v,set,by,min,max,unit)=><View style={{backgroundColor:c.card,borderRadius:24,padding:20,marginVertical:6}}>
    {txt(label)}{txt(`${v} ${unit}`,40)}
    <View style={{flexDirection:'row',gap:12}}>{[-by,by].map(d=><View key={d} style={{flex:1}}>{btn(d<0?'−':'+',()=>set(Math.min(max,Math.max(min,v+d))))}</View>)}</View>
  </View>;
  const save=async()=>{
    N.save(JSON.stringify({age,goal,hours,limit,apps:apps.join(','),hard,session,after,lockMin,dark}));
    await PermissionsAndroid.request('android.permission.POST_NOTIFICATIONS');
    setS(N.status());setEdit(false);
  };
  return <ScrollView style={{backgroundColor:c.bg}} contentContainerStyle={{padding:28,paddingTop:60,paddingBottom:60}}>
    {btn(dark?'Switch to nature':'Switch to black and white',()=>{setDark(!dark);N.theme(!dark)},false)}
    {edit?<>
      {page>0&&btn('Back',()=>setPage(page-1),false)}
      {page===0&&<>{txt('Get your time back.',32)}{txt('A few quick questions.')}</>}
      {page===1&&step('How old are you?',age,setAge,1,13,70,'years')}
      {page===2&&<>{txt(`You likely have about ${75-age} years ahead. What do you want more of?`,22)}{GOALS.map((g,i)=><View key={g}>{btn(g,()=>setGoal(i),goal===i)}</View>)}</>}
      {page===3&&step('How long do you scroll on a normal day?',hours,setHours,0.5,0.5,8,'hours')}
      {page===4&&<>{txt(`${r.lostYears} years of your waking life go to scrolling if nothing changes.`,26)}
        <View style={{flexDirection:'row',flexWrap:'wrap',width:240}}>{Array.from({length:75-age},(_,i)=><View key={i} style={{width:16,height:16,borderRadius:8,margin:4,backgroundColor:i<Math.round(r.lostYears)?(dark?'#FFFFFF':'#A9481F'):(dark?'#3D3D3D':'#C3D3BA')}}/>)}</View>
        {txt(`That’s ${r.daysPerYear} full days a year. An estimate: assumes you live to 75 and are awake 16 hours a day.`)}</>}
      {page===5&&<>{step('What daily limit feels doable?',limit,setLimit,15,15,Math.max(15,hours*60-15),'minutes')}
        {txt(`You would win back ${r.savedYears} years, or ${r.savedDays} full days a year, for: ${GOALS[goal].toLowerCase()}.`)}
        {btn(hard?'Hard Stop is on':'Hard Stop is off',()=>setHard(!hard),hard)}
        {btn(session?'Session rule is on':'Session rule is off',()=>setSession(!session),session)}
        {session&&<>{step('Lock after one sitting of',after,setAfter,5,5,120,'minutes')}{step('Lock for',lockMin,setLockMin,15,15,240,'minutes')}</>}</>}
      {page===6&&<>{txt('Which apps count?',22)}{Object.entries(APPS).map(([k,v])=><View key={k}>{btn(v,()=>setApps(apps.includes(k)?apps.filter(x=>x!==k):[...apps,k]),apps.includes(k))}</View>)}{txt('Making rules looser takes effect tomorrow.',12)}</>}
      {page<6?btn('Continue',()=>setPage(page+1)):btn('Set my limit',()=>{setPage(0);save()})}
    </>:<>
      {txt(`${s.used} min`,56)}
      {txt(`${Math.max(0,s.limit-s.used)} of ${s.limit} minutes left today`)}
      {s.apps.map(k=><View key={k}>{txt(`${APPS[k]}: ${s.per[k]??0} min, opened ${s.opens[k]??0} times`)}</View>)}
      {txt('Last 7 days',20)}
      <View style={{flexDirection:'row',alignItems:'flex-end',height:110,gap:8}}>{Object.keys(s.history).sort().slice(-7).map(d=><View key={d} style={{flex:1,alignItems:'center'}}><View style={{width:'100%',height:Math.min(80,s.history[d]/2),backgroundColor:c.accent}}/><Text style={{color:c.text,fontSize:10}}>{d.slice(8)}</Text></View>)}</View>
      {txt(`Life saved so far: ${(Object.values(s.history).reduce((t,m)=>t+Math.max(0,s.hours*60-m),0)/60).toFixed(1)} hours`)}
      {s.pending&&txt('Your looser rules start tomorrow.')}
      {s.hard&&!s.running&&txt('Warning: Hard Stop is not running. Tap Start, and allow background running.')}
      {!s.usage&&<>{txt('Usage access is off. Doomed reads which app is open, and for how long, to count your time. It stays on this phone.')}{btn('Allow usage access',()=>N.openUsage())}</>}
      {!s.overlay&&<>{txt('Display over other apps is off. Doomed needs it to show the lock screen.')}{btn('Allow display over apps',()=>N.openOverlay())}</>}
      {s.usage&&s.overlay?<>{txt('Hard Stop is ready. No “5 more minutes”.')}{btn('Start Hard Stop',()=>N.start())}</>:txt('Hard Stop is off until both are allowed.')}
      {btn('Allow background running',()=>N.battery(),false)}
      {btn('Change settings',()=>{setPage(1);setEdit(true)},false)}
      {txt('Friend lock: ask someone you trust to type a PIN',20)}
      {[s.hasPin&&['Current PIN',old,setOld],['New PIN, 4 digits or more',pin,setPin]].filter(Boolean).map(([h,v,set])=><TextInput key={h} placeholder={h} placeholderTextColor="#888" value={v} onChangeText={set} secureTextEntry keyboardType="number-pad" style={{color:c.text,backgroundColor:c.card,borderRadius:16,padding:14,marginVertical:4}}/>)}
      {btn('Save PIN',()=>{Alert.alert(N.pin(old,pin)?'PIN saved':'PIN not saved. Check both fields.');setOld('');setPin('')},false)}
      {btn('Delete all my data',()=>Alert.alert('Delete your data?','History and answers go now. Rules and your friend PIN stay; rules switch off tomorrow.',[{text:'Cancel'},{text:'Delete',onPress:()=>{N.wipe();setPage(0);setEdit(true)}}]),false)}
    </>}
  </ScrollView>;
}
