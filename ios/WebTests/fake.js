// Faux sites « connectés », servis à la place des vrais : même barre, même zone de défilement interne, mêmes adresses.
export const instagram = `<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>
*{box-sizing:border-box}body{margin:0;font:14px -apple-system,sans-serif;background:#fff}#s{position:fixed;inset:0;overflow:auto;z-index:0}
#nav{position:fixed;bottom:0;left:0;right:0;height:45px;background:#fff;border-top:1px solid #ddd;z-index:10;display:flex}
#nav>div{flex:1;display:flex;justify-content:center;align-items:center}main{padding-bottom:45px}
#stories{display:flex;overflow-x:auto;gap:12px;padding:10px;height:100px}#stories a{flex:0 0 66px;height:66px;border-radius:50%;border:3px solid #d62976}
article{height:520px;border-bottom:1px solid #ddd}article video{width:100%;height:400px;background:linear-gradient(#fa7e1e,#962fbf)}
.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:2px}.grid a{height:150px;background:#9ab}
.reel{height:100vh;background:#222;color:#fff;padding:80px 20px}</style></head><body><div id="s"><section><main></main></section>
<div id="nav"><div><a href="/">Accueil</a></div><div><a href="/direct/inbox/">Msg</a></div><div><a href="/reels/">Réels</a></div><div><a href="/explore/">Rech</a></div><div><a href="/moi/">Moi</a></div></div></div>
<script>
const main=document.querySelector('main'),s=document.querySelector('#s');window.loads=0;
const clip=(n)=>'<div class="clip" style="height:100vh;position:relative;scroll-snap-align:start"><video data-n="'+n+'" style="width:100%;height:100%;background:#222"></video></div>';
// Lecteur posé par-dessus la conversation, sans changement d'adresse, avec un volet de commentaires.
document.addEventListener('click',e=>{if(e.target.id==='ouvrir')document.body.insertAdjacentHTML('beforeend','<div id="lecteur" style="position:fixed;inset:0;z-index:20;overflow-y:scroll;scroll-snap-type:y mandatory">'+clip('A')+clip('B')+clip('C')+'<div id="coms" style="position:fixed;left:0;right:0;bottom:0;height:200px;overflow-y:auto;background:#fff"><div style="height:2000px">Commentaires</div></div></div>')});
// Même lecteur, vidéo calée en 9:16 sur une hauteur trop courte.
const etroit=(n,video='100%')=>'<div style="height:90vh;width:100vw;scroll-snap-align:start;background:#000"><div class="cadre" style="height:100%;aspect-ratio:9/16;overflow:hidden;position:relative"><div style="width:'+video+';height:100%"><video style="width:100%;height:100%;background:#264"></video></div><b class="coeur" style="position:absolute;top:50%;left:calc(100vw - 50px);width:40px;color:#fff">♥</b></div></div>';
document.addEventListener('click',e=>{if(e.target.id==='etroit')document.body.insertAdjacentHTML('beforeend','<div id="lecteur" style="position:fixed;inset:0;z-index:20;overflow-y:scroll;scroll-snap-type:y mandatory">'+etroit(1,e.target.dataset.video)+etroit(2,e.target.dataset.video)+'</div>')});
const post=(n)=>'<article><a href="/p/P'+n+'/"><time>1 h</time></a><video muted loop data-n="'+n+'"></video></article>';
function render(){const p=location.pathname,q=location.search;s.scrollTop=0;s.onscroll=null;
 if(p==='/'){main.innerHTML=(q?'<h2>Suivis</h2>':'<div id="stories">'+'<a href="/stories/ami/1/"></a>'.repeat(9)+'</div>')+post(1)+post(2)+post(3);
  s.onscroll=()=>{if(s.scrollTop+s.clientHeight>s.scrollHeight-300){window.loads++;main.insertAdjacentHTML('beforeend',post(9))}}}
 else if(p==='/explore/')main.innerHTML='<input placeholder="Rechercher"><div class="grid">'+'<a href="/reel/EXPLORE/"></a>'.repeat(30)+'</div>';
 else if(p==='/direct/t/lecteur/')main.innerHTML='<div class="fil" style="height:3000px"><video style="width:200px"></video><button id="ouvrir">Réel reçu</button><button id="etroit">Réel étroit</button></div>';
 else if(p==='/p/VIDEO/')main.innerHTML=clip('A')+clip('B');
 else if(p==='/direct/t/lien/')main.innerHTML='<a id="shared" href="/p/VIDEO/">Réel reçu</a>';
 else if(p.startsWith('/direct/'))main.innerHTML='<h2>Conversation</h2><a id="shared" href="/reel/SHARED1/">Réel reçu</a>';
 else if(/reels?[/]/.test(p)){const id=(p.match(/reels?[/]([^/]+)/)||[])[1]||'R0';if(p==='/reels/'||p.startsWith('/reel/'))history.replaceState({},'','/reels/'+id+'/');
  main.innerHTML=[id,'NEXT1','NEXT2'].map(i=>'<div class="reel" data-id="'+i+'">Réel '+i+'<video></video></div>').join('');
  s.onscroll=()=>{const i=Math.round(s.scrollTop/innerHeight),e=main.children[i];if(e&&!location.pathname.includes(e.dataset.id))history.replaceState({},'','/reels/'+e.dataset.id+'/')}}
 else main.innerHTML='<h2>'+p+'</h2><a href="/reel/PROFILE/">Réel du profil</a>'}
document.addEventListener('click',e=>{const a=e.target.closest('a');if(!a)return;e.preventDefault();history.pushState({},'',a.getAttribute('href'));render()});
addEventListener('popstate',render);render();
</script></body></html>`;

export const login = `<!doctype html><html><body><section><main><article>Partagez des moments<button>Se connecter</button></article></main></section></body></html>`;

// Mêmes adresses et mêmes « data-e2e » que tiktok.com en version ordinateur.
export const tiktok = `<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>
body{margin:0;background:#000;color:#fff}nav a{display:block;color:#fff;padding:8px}video{width:100%;height:70vh;background:#246}</style></head><body>
<nav><a href="/search" data-e2e="nav-search">Rechercher</a><a href="/"><span data-e2e="nav-foryou">Pour toi</span></a><a href="/explore" data-e2e="nav-explore">Explorer</a>
<a href="/following" data-e2e="nav-following">Suivis</a><button data-e2e="nav-live">LIVE</button><a href="/messages">Messages</a></nav><main></main><script>
const main=document.querySelector('main'),video=(n)=>'<video muted loop data-n="'+n+'"></video>';
function render(){const p=location.pathname;
if(p==='/'||p==='/foryou'||p==='/following')main.innerHTML=video(1)+video(2);
else if(p==='/messages')main.innerHTML='<a id="recue" href="/@ami/video/11">vidéo reçue</a>';
else if(p==='/@ami')main.innerHTML='<a class="v" href="/@ami/video/21">21</a>';
else if(p.includes('/video/'))main.innerHTML=video(3)+'<button id="next">suivante</button><p id="comments">commentaires</p>';
else main.innerHTML='<p>'+p+'</p>';}
addEventListener('popstate',render);
document.addEventListener('click',(e)=>{const a=e.target.closest('a');if(a){e.preventDefault();history.pushState({},'',a.getAttribute('href'));render();}
if(e.target.id==='next'){history.replaceState({},'','/@autre/video/99');render();}});render();
</script></body></html>`;
