const fs=require('fs'),path=require('path');
class N{constructor(t){this.tag=t;this.children=[];this.style={};this.dataset={};this.attrs={};this.className='';this.listeners={};this.classList={add(){},remove(){},toggle(){}};this._text='';}
 append(...c){for(const x of c)this.children.push(x);} appendChild(c){this.children.push(c);return c;} removeChild(){} remove(){} insertBefore(c){this.children.push(c);return c;}
 addEventListener(e,f){this.listeners[e]=f;} setAttribute(k,v){this.attrs[k]=v;} getAttribute(k){return this.attrs[k];} querySelector(){return new N('q');} querySelectorAll(){return [];} getContext(){return new Proxy({}, {get:()=>()=>({})});}
 set textContent(v){this._text=String(v);this.children=[];} get textContent(){return this._text+this.children.map(c=>c.textContent||c.data||'').join('');} set innerHTML(v){this._html=v;this.children=[];} get innerHTML(){return this._html||'';} focus(){} click(){}}
global.Node=N; const root=new N('main');
global.document={createElement:t=>new N(t),createTextNode:s=>({data:s,textContent:s,__proto__:{}}),getElementById:()=>root,querySelector:()=>new N('q'),querySelectorAll:()=>[],body:new N('body'),addEventListener(){}};
const st={};global.localStorage={getItem:k=>k in st?st[k]:null,setItem:(k,v)=>{st[k]=String(v)},removeItem:k=>{delete st[k]}};
let start;global.window={addEventListener:(e,f)=>{if(e==='DOMContentLoaded')start=f;}};global.alert=()=>{};global.confirm=()=>true;global.requestAnimationFrame=f=>0;global.setInterval=()=>0;
global.Chart=function(){return {update(){},destroy(){}}};
const dir=process.argv[2];const html=fs.readFileSync(path.join(dir,'index.html'),'utf8');const srcs=[...html.matchAll(/<script src="([^"]+)"/g)].map(m=>m[1]);
const vm=require('vm');const ctx=vm.createContext(Object.assign(global,{}));
for(const s of srcs){const code=fs.readFileSync(path.join(dir,s),'utf8');try{vm.runInThisContext(code+"\n;globalThis.App=typeof App!=='undefined'?App:globalThis.App;",{filename:s});console.log('loaded',s);}catch(e){console.log('LOAD ERROR',s,e.message);}}
start&&start();const sec=root.children.map(c=>c.id+':'+(c.children.length||c._text.slice(0,60)));console.log('sections',JSON.stringify(sec));
