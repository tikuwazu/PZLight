const fs=require("fs"),path=require("path");
const compiler=require(process.argv[2]||"@webgpu/glslang")();
let code='#pragma once\n';
for(const stage of ['vertex','fragment','compute']){
    const src=fs.readFileSync(path.join(__dirname,"Iso."+stage.slice(0,4)),"utf8");
    const words=compiler.compileGLSL(src,stage);
    if(words[0]!==0x07230203)throw Error("SPIR-V");
    console.log(stage,words.length);
    code+='static constexpr uint32_t '+stage+'Code[]={'+Array.from(words).join(',')+'};\n';
}
fs.writeFileSync(process.argv[3]||"IsoSpv.h",code);