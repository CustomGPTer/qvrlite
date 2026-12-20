// SPDX-License-Identifier: GPL-3.0-only
// QVRLite – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
// Rasterise the editable SVG sources for Android drawable-nodpi. Requires sharp.
const fs=require('fs');const path=require('path');
const sharp=require(process.env.QVR_NODE_MODULES?path.join(process.env.QVR_NODE_MODULES,'sharp'):'sharp');
const root=path.resolve(__dirname,'..');
(async()=>{for(const file of fs.readdirSync(path.join(root,'assets/icon-pack')).filter(x=>x.endsWith('.svg'))){await sharp(path.join(root,'assets/icon-pack',file)).resize(512,512).png().toFile(path.join(root,'app/src/main/res/drawable-nodpi','pack_'+file.replace('.svg','.png')));}process.stdout.write('Rendered 10 built-in icon PNGs\n');})();
