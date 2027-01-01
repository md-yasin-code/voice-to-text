import express from "express";
const app = express();
app.use(express.json({ limit: "64kb" }));
const providers = [
 { name: "anthropic", enabled: () => !!process.env.ANTHROPIC_API_KEY, call: async (text) => {
   const r = await fetch("https://api.anthropic.com/v1/messages", { method:"POST", headers:{"content-type":"application/json","x-api-key":process.env.ANTHROPIC_API_KEY,"anthropic-version":"2023-06-01"}, body:JSON.stringify({model:process.env.ANTHROPIC_MODEL || "claude-3-5-haiku-latest",max_tokens:700,messages:[{role:"user",content:"Clean up this dictated text. Preserve meaning, language and tone. Return only the corrected text:\n\n"+text}]}) });
   const d = await r.json(); if(!r.ok) throw Error(d.error?.message || "Anthropic HTTP "+r.status); return d.content?.map(x=>x.text||"").join("").trim();
 }},
 { name: "gemini", enabled: () => !!process.env.GEMINI_API_KEY, call: async (text) => {
   const model=process.env.GEMINI_MODEL || "gemini-2.0-flash";
   const r=await fetch("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent?key="+process.env.GEMINI_API_KEY,{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({contents:[{parts:[{text:"Clean up this dictated text. Preserve meaning, language and tone. Return only the corrected text:\n\n"+text}]}]})});
   const d=await r.json(); if(!r.ok) throw Error(d.error?.message || "Gemini HTTP "+r.status); return d.candidates?.[0]?.content?.parts?.map(x=>x.text||"").join("").trim();
 }},
 { name: "openai", enabled: () => !!process.env.OPENAI_API_KEY, call: async (text) => {
   const r=await fetch("https://api.openai.com/v1/chat/completions",{method:"POST",headers:{"content-type":"application/json",authorization:"Bearer "+process.env.OPENAI_API_KEY},body:JSON.stringify({model:process.env.OPENAI_MODEL || "gpt-4o-mini",messages:[{role:"system",content:"Clean up dictated text. Preserve meaning, language and tone. Return only the corrected text."},{role:"user",content:text}]})});
   const d=await r.json(); if(!r.ok) throw Error(d.error?.message || "OpenAI HTTP "+r.status); return d.choices?.[0]?.message?.content?.trim();
 }}
];
app.get("/health",(_req,res)=>res.json({ok:true,service:"voiceflow-ai-router"}));
app.post("/v1/cleanup",async(req,res)=>{
 const text=typeof req.body?.text==="string"?req.body.text.trim():"";
 if(!text || text.length>12000) return res.status(400).json({error:"text must contain 1–12000 characters"});
 const errors=[];
 for(const provider of providers){
  if(!provider.enabled()) continue;
  try { const output=await provider.call(text); if(output) return res.json({text:output,provider:provider.name,fallback:errors.length>0}); errors.push(provider.name+": empty response"); }
  catch(e){errors.push(provider.name+": "+e.message);}
 }
 return res.status(503).json({error:"All configured AI providers are unavailable",details:errors});
});
const port=Number(process.env.PORT||8787);
app.listen(port,()=>console.log("VoiceFlow router listening on "+port));