import * as THREE from 'three';
import { EffectComposer } from './EffectComposer.js';
import { RenderPass } from './RenderPass.js';
import { UnrealBloomPass } from './UnrealBloomPass.js';
import { ShaderPass } from './ShaderPass.js';
import { OutputPass } from './OutputPass.js';

const GLYPHS = ['{', '}', '<', '>', '/', '=', ';', '(', ')', '0', '1', '#', '$', '*', '&', '%'];

let renderer = null;
let scene = null;
let camera = null;
let composer = null;
let bloomPass = null;
let postPass = null;
let rafId = 0;
let disposed = false;
let paused = false;
let reducedMotion = false;
let dirty = true;

let theme = {
  background: '#06050E',
  gradientTop: '#15113A',
  accent: '#FFB547',
  accentSecondary: '#FF8A3D',
  lagoon: '#3FE0D0',
  lotus: '#FF6FAE',
  textPrimary: '#EEE9FF',
  surface: '#17143A',
  lowRam: false,
};

let state = {
  phase: 'BUILDING',
  stage: 0,
  progress: 0.08,
  sections: [],
  log: [],
  logSeq: 0,
  chars: 0,
};

let coreGroup = null;
let coreSphere = null;
let coreUniforms = null;
let wireIco = null;
let gyroRings = [];
let haloSprite = null;
let gridUniforms = null;
let glyphPoints = null;
let glyphData = [];
let dustPoints = null;
let beams = [];
let shockwaves = [];
let slabs = [];
let stageNodes = [];
let stageArcs = [];
let logCards = [];

let ripples = new Array(6).fill(null).map(() => ({ center: new THREE.Vector2(0, 0), time: -10 }));
let nextRippleIdx = 0;
let lastStage = -1;
let lastLogSeq = -1;
let revealing = false;
let revealStart = 0;
let flyInTime = 0;
let kickIntensity = 0;
let orbitAngle = 0;
let dragOffset = { x: 0, y: 0 };
let tiltOffset = { x: 0, y: 0 };
let pointerDown = false;
let lastPointer = { x: 0, y: 0 };

const VignetteChromaShader = {
  uniforms: {
    tDiffuse: { value: null },
    uChroma: { value: 0.0022 },
    uVignette: { value: 0.42 },
  },
  vertexShader: `
    varying vec2 vUv;
    void main() {
      vUv = uv;
      gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
    }
  `,
  fragmentShader: `
    uniform sampler2D tDiffuse;
    uniform float uChroma;
    uniform float uVignette;
    varying vec2 vUv;
    void main() {
      vec2 dir = vUv - vec2(0.5);
      float dist = length(dir);
      vec2 off = dir * uChroma * (0.5 + dist);
      float r = texture2D(tDiffuse, vUv + off).r;
      float g = texture2D(tDiffuse, vUv).g;
      float b = texture2D(tDiffuse, vUv - off).b;
      vec3 col = vec3(r, g, b);
      float vig = smoothstep(0.95, 0.28, dist * (1.0 + uVignette));
      col *= mix(0.52, 1.0, vig);
      gl_FragColor = vec4(col, 1.0);
    }
  `,
};

function makeGlowTexture(hexA, hexB) {
  const c = document.createElement('canvas');
  c.width = 128;
  c.height = 128;
  const ctx = c.getContext('2d');
  const g = ctx.createRadialGradient(64, 64, 2, 64, 64, 62);
  g.addColorStop(0, '#FFFFFF');
  g.addColorStop(0.25, hexA);
  g.addColorStop(0.6, hexB);
  g.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 128, 128);
  const tex = new THREE.CanvasTexture(c);
  tex.needsUpdate = true;
  return tex;
}

function makeGlyphAtlas() {
  const c = document.createElement('canvas');
  c.width = 512;
  c.height = 512;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, 512, 512);
  ctx.font = 'bold 78px monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillStyle = '#FFFFFF';
  for (let i = 0; i < 16; i++) {
    const col = i % 4;
    const row = Math.floor(i / 4);
    ctx.fillText(GLYPHS[i], col * 128 + 64, row * 128 + 64);
  }
  const tex = new THREE.CanvasTexture(c);
  tex.needsUpdate = true;
  return tex;
}

function buildBackdrop() {
  const geo = new THREE.SphereGeometry(60, 32, 24);
  const mat = new THREE.ShaderMaterial({
    side: THREE.BackSide,
    depthWrite: false,
    uniforms: {
      uTop: { value: new THREE.Color(theme.gradientTop) },
      uBottom: { value: new THREE.Color(theme.background) },
      uAccent: { value: new THREE.Color(theme.lotus) },
      uLagoon: { value: new THREE.Color(theme.lagoon) },
      uTime: { value: 0 },
    },
    vertexShader: `
      varying vec3 vPos;
      void main() {
        vPos = normalize(position);
        gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
      }
    `,
    fragmentShader: `
      uniform vec3 uTop;
      uniform vec3 uBottom;
      uniform vec3 uAccent;
      uniform vec3 uLagoon;
      uniform float uTime;
      varying vec3 vPos;
      void main() {
        float h = clamp(vPos.y * 0.5 + 0.5, 0.0, 1.0);
        vec3 col = mix(uBottom, uTop, pow(h, 0.85));
        float neb = sin(vPos.x * 4.0 + uTime * 0.12) * cos(vPos.z * 3.5 - uTime * 0.09);
        col += uAccent * max(0.0, neb) * 0.06;
        col += uLagoon * max(0.0, -neb) * 0.05;
        gl_FragColor = vec4(col, 1.0);
      }
    `,
  });
  const mesh = new THREE.Mesh(geo, mat);
  mesh.userData.isBackdrop = true;
  scene.add(mesh);
}

function buildFloorGrid() {
  const geo = new THREE.PlaneGeometry(46, 46, 1, 1);
  geo.rotateX(-Math.PI / 2);
  gridUniforms = {
    uTime: { value: 0 },
    uGridColor: { value: new THREE.Color(theme.lagoon) },
    uAccent: { value: new THREE.Color(theme.accent) },
    uRipples: { value: ripples.map((r) => new THREE.Vector3(r.center.x, r.center.y, r.time)) },
  };
  const mat = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    uniforms: gridUniforms,
    vertexShader: `
      varying vec3 vWorld;
      void main() {
        vec4 wp = modelMatrix * vec4(position, 1.0);
        vWorld = wp.xyz;
        gl_Position = projectionMatrix * viewMatrix * wp;
      }
    `,
    fragmentShader: `
      uniform float uTime;
      uniform vec3 uGridColor;
      uniform vec3 uAccent;
      uniform vec3 uRipples[6];
      varying vec3 vWorld;
      void main() {
        vec2 coord = vWorld.xz * 0.9;
        vec2 grid = abs(fract(coord - 0.5) - 0.5) / fwidth(coord);
        float line = 1.0 - min(min(grid.x, grid.y), 1.0);
        float dist = length(vWorld.xz);
        float fade = exp(-dist * 0.085);
        float rip = 0.0;
        for (int i = 0; i < 6; i++) {
          float age = uTime - uRipples[i].z;
          if (age > 0.0 && age < 3.0) {
            float d = length(vWorld.xz - uRipples[i].xy);
            float ring = exp(-abs(d - age * 5.2) * 1.4) * (1.0 - age / 3.0);
            rip += ring;
          }
        }
        vec3 col = mix(uGridColor, uAccent, clamp(rip, 0.0, 1.0));
        float alpha = clamp((line * 0.24 + rip * 0.55) * fade, 0.0, 0.85);
        gl_FragColor = vec4(col, alpha);
      }
    `,
  });
  const mesh = new THREE.Mesh(geo, mat);
  mesh.position.y = -2.2;
  scene.add(mesh);
}

function buildReactorCore() {
  coreGroup = new THREE.Group();
  scene.add(coreGroup);

  coreUniforms = {
    uTime: { value: 0 },
    uCore: { value: new THREE.Color(theme.accent) },
    uRim: { value: new THREE.Color(theme.lotus) },
    uPower: { value: 0.4 },
  };
  const coreGeo = new THREE.SphereGeometry(0.95, 42, 42);
  const coreMat = new THREE.ShaderMaterial({
    transparent: true,
    uniforms: coreUniforms,
    vertexShader: `
      varying vec3 vNormal;
      varying vec3 vViewPos;
      void main() {
        vNormal = normalize(normalMatrix * normal);
        vec4 mv = modelViewMatrix * vec4(position, 1.0);
        vViewPos = -mv.xyz;
        gl_Position = projectionMatrix * mv;
      }
    `,
    fragmentShader: `
      uniform float uTime;
      uniform vec3 uCore;
      uniform vec3 uRim;
      uniform float uPower;
      varying vec3 vNormal;
      varying vec3 vViewPos;
      void main() {
        vec3 V = normalize(vViewPos);
        float fresnel = pow(1.0 - max(dot(normalize(vNormal), V), 0.0), 2.5);
        float pulse = 0.85 + 0.15 * sin(uTime * 3.1);
        vec3 col = mix(uCore * 0.55, uRim, fresnel) * (0.8 + uPower * 0.8) * pulse;
        gl_FragColor = vec4(col, 0.92);
      }
    `,
  });
  coreSphere = new THREE.Mesh(coreGeo, coreMat);
  coreGroup.add(coreSphere);

  wireIco = new THREE.Mesh(
    new THREE.IcosahedronGeometry(1.26, 1),
    new THREE.MeshBasicMaterial({
      color: new THREE.Color(theme.lagoon),
      wireframe: true,
      transparent: true,
      opacity: 0.35,
    }),
  );
  coreGroup.add(wireIco);

  const ringColors = [theme.accent, theme.lagoon, theme.lotus];
  for (let i = 0; i < 3; i++) {
    const ring = new THREE.Mesh(
      new THREE.TorusGeometry(1.55 + i * 0.24, 0.018, 12, 72),
      new THREE.MeshBasicMaterial({
        color: new THREE.Color(ringColors[i]),
        transparent: true,
        opacity: 0.65,
      }),
    );
    ring.rotation.set(i * 0.7, i * 1.1, 0);
    coreGroup.add(ring);
    gyroRings.push(ring);
  }

  haloSprite = new THREE.Sprite(
    new THREE.SpriteMaterial({
      map: makeGlowTexture(theme.accent, theme.lotus),
      transparent: true,
      opacity: 0.55,
      blending: THREE.AdditiveBlending,
      depthWrite: false,
    }),
  );
  haloSprite.scale.set(5.2, 5.2, 1);
  coreGroup.add(haloSprite);
}

function buildGlyphParticles() {
  const count = theme.lowRam ? 900 : 1800;
  const positions = new Float32Array(count * 3);
  const glyphIdx = new Float32Array(count);
  const atlas = makeGlyphAtlas();

  glyphData = [];
  for (let i = 0; i < count; i++) {
    const r = 2.6 + Math.random() * 8.0;
    const angle = Math.random() * Math.PI * 2;
    const y = (Math.random() - 0.5) * 4.2;
    glyphData.push({ r, angle, y, speed: 0.35 + Math.random() * 0.75 });
    positions[i * 3] = Math.cos(angle) * r;
    positions[i * 3 + 1] = y;
    positions[i * 3 + 2] = Math.sin(angle) * r;
    glyphIdx[i] = Math.floor(Math.random() * 16);
  }

  const geo = new THREE.BufferGeometry();
  geo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
  geo.setAttribute('aGlyph', new THREE.BufferAttribute(glyphIdx, 1));

  const mat = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
    uniforms: {
      uAtlas: { value: atlas },
      uColorA: { value: new THREE.Color(theme.accent) },
      uColorB: { value: new THREE.Color(theme.lagoon) },
      uBurst: { value: 0 },
    },
    vertexShader: `
      attribute float aGlyph;
      varying float vGlyph;
      varying float vDist;
      void main() {
        vGlyph = aGlyph;
        vec4 mv = modelViewMatrix * vec4(position, 1.0);
        vDist = length(position);
        gl_PointSize = clamp(210.0 / max(-mv.z, 1.0), 6.0, 26.0);
        gl_Position = projectionMatrix * mv;
      }
    `,
    fragmentShader: `
      uniform sampler2D uAtlas;
      uniform vec3 uColorA;
      uniform vec3 uColorB;
      uniform float uBurst;
      varying float vGlyph;
      varying float vDist;
      void main() {
        float colIdx = mod(vGlyph, 4.0);
        float rowIdx = floor(vGlyph / 4.0);
        vec2 uv = vec2(gl_PointCoord.x, 1.0 - gl_PointCoord.y) * 0.25 + vec2(colIdx * 0.25, (3.0 - rowIdx) * 0.25);
        vec4 tex = texture2D(uAtlas, uv);
        if (tex.a < 0.08) discard;
        vec3 col = mix(uColorA, uColorB, clamp(vDist / 9.0, 0.0, 1.0));
        gl_FragColor = vec4(col, tex.a * (0.55 + uBurst * 0.45));
      }
    `,
  });

  glyphPoints = new THREE.Points(geo, mat);
  scene.add(glyphPoints);
}

function buildDustAndPools() {
  // Subtle ambient dust
  const dustCount = 260;
  const dPos = new Float32Array(dustCount * 3);
  for (let i = 0; i < dustCount; i++) {
    dPos[i * 3] = (Math.random() - 0.5) * 22;
    dPos[i * 3 + 1] = (Math.random() - 0.5) * 12;
    dPos[i * 3 + 2] = (Math.random() - 0.5) * 22;
  }
  const dGeo = new THREE.BufferGeometry();
  dGeo.setAttribute('position', new THREE.BufferAttribute(dPos, 3));
  dustPoints = new THREE.Points(
    dGeo,
    new THREE.PointsMaterial({
      color: new THREE.Color(theme.textPrimary),
      size: 0.045,
      transparent: true,
      opacity: 0.32,
    }),
  );
  scene.add(dustPoints);

  // 22 pooled data beams
  for (let i = 0; i < 22; i++) {
    const geo = new THREE.CylinderGeometry(0.012, 0.012, 1.0, 6);
    const mat = new THREE.MeshBasicMaterial({
      color: new THREE.Color(i % 2 === 0 ? theme.lagoon : theme.accent),
      transparent: true,
      opacity: 0,
      blending: THREE.AdditiveBlending,
    });
    const mesh = new THREE.Mesh(geo, mat);
    mesh.visible = false;
    scene.add(mesh);
    beams.push({ mesh, active: false, progress: 0, start: new THREE.Vector3(), end: new THREE.Vector3() });
  }

  // 4 pooled shockwaves
  const waveTex = makeGlowTexture(theme.accent, theme.lagoon);
  for (let i = 0; i < 4; i++) {
    const sprite = new THREE.Sprite(
      new THREE.SpriteMaterial({
        map: waveTex,
        transparent: true,
        opacity: 0,
        blending: THREE.AdditiveBlending,
        depthWrite: false,
      }),
    );
    sprite.visible = false;
    scene.add(sprite);
    shockwaves.push({ sprite, active: false, age: 0 });
  }
}

function buildSlabs() {
  const slabGeo = new THREE.PlaneGeometry(1.45, 0.96);
  for (let i = 0; i < 10; i++) {
    const angle = (i / 10) * Math.PI * 2;
    const radius = 3.55 + (i % 2) * 0.45;
    const mat = new THREE.ShaderMaterial({
      transparent: true,
      side: THREE.DoubleSide,
      uniforms: {
        uBirth: { value: 0 },
        uStyled: { value: 0 },
        uMotion: { value: 0 },
        uTime: { value: 0 },
        uIsHero: { value: i === 0 ? 1 : 0 },
        uBase: { value: new THREE.Color(theme.surface) },
        uAccent: { value: new THREE.Color(theme.accent) },
        uLagoon: { value: new THREE.Color(theme.lagoon) },
      },
      vertexShader: `
        varying vec2 vUv;
        void main() {
          vUv = uv;
          gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
        }
      `,
      fragmentShader: `
        uniform float uBirth;
        uniform float uStyled;
        uniform float uMotion;
        uniform float uTime;
        uniform float uIsHero;
        uniform vec3 uBase;
        uniform vec3 uAccent;
        uniform vec3 uLagoon;
        varying vec2 vUv;
        float sdRoundRect(vec2 p, vec2 b, float r) {
          vec2 q = abs(p) - b + r;
          return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }
        void main() {
          vec2 p = vUv - 0.5;
          float d = sdRoundRect(p, vec2(0.47, 0.45), 0.06);
          if (d > 0.0) discard;
          float scan = step(1.0 - vUv.y, uBirth);
          if (scan < 0.5) discard;
          vec3 col = uBase;
          float rim = smoothstep(-0.025, 0.0, d);
          col += mix(uLagoon, uAccent, uIsHero) * rim * 0.65;
          if (uStyled > 0.5) {
            float bar1 = step(0.15, vUv.x) * step(vUv.x, 0.85) * step(0.55, vUv.y) * step(vUv.y, 0.65);
            float bar2 = step(0.15, vUv.x) * step(vUv.x, 0.62) * step(0.35, vUv.y) * step(vUv.y, 0.44);
            col += uAccent * bar1 * 0.25 + uLagoon * bar2 * 0.22;
          }
          if (uIsHero > 0.5) {
            float dotY = step(0.84, vUv.y) * step(vUv.y, 0.90);
            float dots = step(0.10, vUv.x) * step(vUv.x, 0.24) * dotY;
            col += uAccent * dots * 0.85;
          }
          if (uMotion > 0.5) {
            float shimmer = exp(-abs(vUv.x - fract(uTime * 0.45)) * 12.0) * 0.35;
            col += vec3(1.0) * shimmer;
          }
          gl_FragColor = vec4(col, 0.82 * uBirth);
        }
      `,
    });
    const mesh = new THREE.Mesh(slabGeo, mat);
    mesh.position.set(Math.cos(angle) * radius, (i % 3 - 1) * 0.62, Math.sin(angle) * radius);
    mesh.lookAt(0, mesh.position.y * 0.4, 0);
    mesh.visible = false;
    scene.add(mesh);
    slabs.push({ mesh, basePos: mesh.position.clone(), active: false, birth: 0 });
  }
}

function buildStageNodes() {
  const ringR = 2.65;
  for (let i = 0; i < 6; i++) {
    const a = (i / 6) * Math.PI * 2 - Math.PI / 2;
    const node = new THREE.Mesh(
      new THREE.OctahedronGeometry(0.13, 0),
      new THREE.MeshBasicMaterial({
        color: new THREE.Color(theme.textPrimary),
        transparent: true,
        opacity: 0.35,
      }),
    );
    node.position.set(Math.cos(a) * ringR, -1.65, Math.sin(a) * ringR);
    scene.add(node);
    stageNodes.push(node);

    const arcGeo = new THREE.BufferGeometry().setFromPoints([
      node.position.clone(),
      new THREE.Vector3(0, 0, 0),
    ]);
    const arcMat = new THREE.LineBasicMaterial({
      color: new THREE.Color(theme.accent),
      transparent: true,
      opacity: 0.12,
    });
    const arc = new THREE.Line(arcGeo, arcMat);
    scene.add(arc);
    stageArcs.push(arc);
  }
}

function makeLogTexture(text) {
  const c = document.createElement('canvas');
  c.width = 512;
  c.height = 112;
  const ctx = c.getContext('2d');
  ctx.fillStyle = 'rgba(23, 20, 58, 0.84)';
  ctx.strokeStyle = 'rgba(255, 181, 71, 0.55)';
  ctx.lineWidth = 3;
  ctx.beginPath();
  ctx.roundRect(6, 6, 500, 100, 22);
  ctx.fill();
  ctx.stroke();
  ctx.fillStyle = '#EEE9FF';
  ctx.font = '600 28px sans-serif';
  ctx.textBaseline = 'middle';
  ctx.fillText(text.slice(0, 34), 28, 56);
  const tex = new THREE.CanvasTexture(c);
  tex.needsUpdate = true;
  return tex;
}

function updateLogCards(lines) {
  while (logCards.length > 0) {
    const card = logCards.pop();
    scene.remove(card);
    card.material.map?.dispose();
    card.material.dispose();
  }
  const visible = (lines || []).slice(0, 4);
  visible.forEach((line, idx) => {
    const sprite = new THREE.Sprite(
      new THREE.SpriteMaterial({
        map: makeLogTexture(line),
        transparent: true,
        opacity: 0.9 - idx * 0.16,
      }),
    );
    sprite.scale.set(2.3, 0.5, 1);
    sprite.position.set(-2.2 + (idx % 2) * 4.4, 1.5 - idx * 0.58, 1.2 - idx * 0.4);
    scene.add(sprite);
    logCards.push(sprite);
  });
}

function triggerRipple(x = 0, z = 0) {
  if (!gridUniforms) return;
  ripples[nextRippleIdx] = {
    center: new THREE.Vector2(x, z),
    time: gridUniforms.uTime.value,
  };
  nextRippleIdx = (nextRippleIdx + 1) % 6;
  gridUniforms.uRipples.value = ripples.map((r) => new THREE.Vector3(r.center.x, r.center.y, r.time));
}

function spawnBeam() {
  const b = beams.find((item) => !item.active);
  if (!b) return;
  const a = Math.random() * Math.PI * 2;
  b.start.set(Math.cos(a) * 5.2, (Math.random() - 0.5) * 3.0, Math.sin(a) * 5.2);
  b.end.set(0, 0, 0);
  b.progress = 0;
  b.active = true;
  b.mesh.visible = true;
}

function spawnShockwave() {
  const s = shockwaves.find((item) => !item.active);
  if (!s) return;
  s.active = true;
  s.age = 0;
  s.sprite.visible = true;
  s.sprite.scale.set(1, 1, 1);
}

function setupComposer() {
  const w = window.innerWidth;
  const h = window.innerHeight;
  composer = new EffectComposer(renderer);
  composer.addPass(new RenderPass(scene, camera));
  bloomPass = new UnrealBloomPass(
    new THREE.Vector2(Math.max(1, Math.floor(w * 0.5)), Math.max(1, Math.floor(h * 0.5))),
    0.34,
    0.42,
    0.55,
  );
  composer.addPass(bloomPass);
  postPass = new ShaderPass(VignetteChromaShader);
  composer.addPass(postPass);
  composer.addPass(new OutputPass());
}

function renderFrame(dt, elapsed) {
  if (!renderer || disposed) return;

  if (coreUniforms) {
    coreUniforms.uTime.value = elapsed;
    coreUniforms.uPower.value = 0.35 + state.progress * 0.85;
  }
  if (gridUniforms) {
    gridUniforms.uTime.value = elapsed;
  }
  scene.children.forEach((child) => {
    if (child.userData.isBackdrop && child.material?.uniforms?.uTime) {
      child.material.uniforms.uTime.value = elapsed;
    }
  });

  if (bloomPass) {
    bloomPass.strength = 0.34 + state.progress * 0.14;
  }

  if (coreGroup && !reducedMotion) {
    coreSphere.rotation.y += dt * 0.35;
    wireIco.rotation.y -= dt * 0.42;
    wireIco.rotation.x += dt * 0.18;
    gyroRings.forEach((ring, i) => {
      ring.rotation.x += dt * (0.35 + i * 0.18);
      ring.rotation.y += dt * (0.28 - i * 0.12);
    });
  }

  if (glyphPoints && !reducedMotion) {
    const pos = glyphPoints.geometry.attributes.position;
    const speedMult = 1.0 + state.progress * 1.4;
    for (let i = 0; i < glyphData.length; i++) {
      const g = glyphData[i];
      g.angle += dt * g.speed * 0.45 * speedMult;
      g.r -= dt * 0.45 * speedMult;
      if (g.r < 1.1) {
        g.r = 9.5 + Math.random() * 2.5;
      }
      pos.setXYZ(i, Math.cos(g.angle) * g.r, g.y + Math.sin(elapsed + i) * 0.04, Math.sin(g.angle) * g.r);
    }
    pos.needsUpdate = true;
  }

  // Update beams
  if (!reducedMotion && state.phase === 'BUILDING' && Math.random() < 0.14) {
    spawnBeam();
  }
  beams.forEach((b) => {
    if (!b.active) return;
    b.progress += dt * 1.8;
    if (b.progress >= 1) {
      b.active = false;
      b.mesh.visible = false;
      return;
    }
    b.mesh.position.lerpVectors(b.start, b.end, b.progress);
    b.mesh.lookAt(b.end);
    b.mesh.rotateX(Math.PI / 2);
    b.mesh.material.opacity = Math.sin(b.progress * Math.PI) * 0.85;
  });

  // Update shockwaves
  shockwaves.forEach((s) => {
    if (!s.active) return;
    s.age += dt;
    if (s.age > 1.1) {
      s.active = false;
      s.sprite.visible = false;
      return;
    }
    const sc = 1.0 + s.age * 11.0;
    s.sprite.scale.set(sc, sc, 1);
    s.sprite.material.opacity = (1.0 - s.age / 1.1) * 0.65;
  });

  // Update slabs birth & staging
  const targetSlabs = Math.min(10, Math.max(1, (state.sections?.length || 0) + (state.stage >= 1 ? 2 : 0)));
  slabs.forEach((s, i) => {
    if (i < targetSlabs) {
      s.active = true;
      s.mesh.visible = true;
      s.birth = Math.min(1, s.birth + dt * 1.8);
    }
    const u = s.mesh.material.uniforms;
    u.uBirth.value = s.birth;
    u.uStyled.value = state.stage >= 2 ? 1 : 0;
    u.uMotion.value = state.stage >= 4 ? 1 : 0;
    u.uTime.value = elapsed;
    if (state.phase === 'FAILED') {
      s.mesh.position.lerp(s.basePos.clone().multiplyScalar(1.45), dt * 2.0);
    } else if (revealing) {
      const rp = Math.min(1, (elapsed - revealStart) / 1.45);
      s.mesh.position.lerp(new THREE.Vector3(0, 0, 5.2), rp * 0.14);
      s.mesh.lookAt(camera.position);
    }
  });

  // Stage nodes highlight
  stageNodes.forEach((n, i) => {
    const lit = i <= state.stage;
    n.material.color.set(lit ? theme.accent : theme.textPrimary);
    n.material.opacity = lit ? 0.95 : 0.28;
    stageArcs[i].material.opacity = lit ? 0.55 : 0.1;
  });

  // Camera fly-in + orbit + kick + reveal
  flyInTime = Math.min(1, flyInTime + dt * 0.5);
  const easeFly = 1 - Math.pow(1 - flyInTime, 3);
  if (!reducedMotion) orbitAngle += dt * 0.16;
  kickIntensity = Math.max(0, kickIntensity - dt * 2.2);

  let camDist = THREE.MathUtils.lerp(14.5, 7.6, easeFly) - kickIntensity * 0.55;
  let fov = 48 + kickIntensity * 5.0;

  if (revealing) {
    const rp = Math.min(1, (elapsed - revealStart) / 1.45);
    camDist = THREE.MathUtils.lerp(7.6, 2.6, rp * rp);
    fov = 48 + Math.sin(rp * Math.PI) * 18;
    if (glyphPoints) {
      glyphPoints.material.uniforms.uBurst.value = Math.sin(rp * Math.PI);
    }
    if (rp >= 1) {
      revealing = false;
      window.ForgeBridge?.onRevealFinished?.();
    }
  }

  camera.fov = fov;
  camera.updateProjectionMatrix();

  const totalAngle = orbitAngle + dragOffset.x + tiltOffset.x * 0.25;
  const camY = 1.65 + dragOffset.y + tiltOffset.y * 0.3 + Math.sin(elapsed * 31) * kickIntensity * 0.08;
  camera.position.set(Math.sin(totalAngle) * camDist, camY, Math.cos(totalAngle) * camDist);
  camera.lookAt(0, 0, 0);

  composer.render();
}

let lastTime = 0;
function loop(nowMs) {
  if (disposed) return;
  rafId = requestAnimationFrame(loop);
  if (paused) return;
  if (reducedMotion && !dirty && !revealing) return;
  dirty = false;

  const t = nowMs * 0.001;
  const dt = lastTime === 0 ? 0.016 : Math.min(0.05, t - lastTime);
  lastTime = t;
  renderFrame(dt, t);
}

function attachInputHandlers() {
  window.addEventListener('pointerdown', (e) => {
    pointerDown = true;
    lastPointer = { x: e.clientX, y: e.clientY };
    triggerRipple((Math.random() - 0.5) * 4, (Math.random() - 0.5) * 4);
    dirty = true;
  });
  window.addEventListener('pointermove', (e) => {
    if (!pointerDown) return;
    const dx = e.clientX - lastPointer.x;
    const dy = e.clientY - lastPointer.y;
    lastPointer = { x: e.clientX, y: e.clientY };
    dragOffset.x += dx * 0.005;
    dragOffset.y = THREE.MathUtils.clamp(dragOffset.y + dy * 0.006, -1.2, 1.8);
    dirty = true;
  });
  window.addEventListener('pointerup', () => {
    pointerDown = false;
  });
  window.addEventListener('deviceorientation', (e) => {
    if (reducedMotion) return;
    const g = (e.gamma || 0) / 45;
    const b = (e.beta || 0) / 45;
    tiltOffset.x = THREE.MathUtils.clamp(g, -1, 1);
    tiltOffset.y = THREE.MathUtils.clamp(b - 0.5, -1, 1);
  });
  window.addEventListener('resize', () => {
    if (!renderer || !camera || !composer) return;
    const w = window.innerWidth;
    const h = window.innerHeight;
    camera.aspect = w / Math.max(1, h);
    camera.updateProjectionMatrix();
    renderer.setSize(w, h);
    composer.setSize(w, h);
    dirty = true;
  });
  document.addEventListener('visibilitychange', () => {
    paused = document.hidden;
    if (!paused) lastTime = 0;
  });
}

function initScene(themeJson) {
  try {
    if (themeJson) {
      theme = { ...theme, ...(typeof themeJson === 'string' ? JSON.parse(themeJson) : themeJson) };
    }
    disposed = false;
    document.body.classList.remove('forge-failed');

    renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' });
    const dprCap = theme.lowRam ? 1.5 : 2.0;
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, dprCap));
    renderer.setSize(window.innerWidth, window.innerHeight);
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.05;
    document.body.appendChild(renderer.domElement);

    scene = new THREE.Scene();
    camera = new THREE.PerspectiveCamera(48, window.innerWidth / Math.max(1, window.innerHeight), 0.1, 140);
    camera.position.set(0, 2.2, 14.5);

    buildBackdrop();
    buildFloorGrid();
    buildReactorCore();
    buildGlyphParticles();
    buildDustAndPools();
    buildSlabs();
    buildStageNodes();
    setupComposer();
    attachInputHandlers();

    rafId = requestAnimationFrame(loop);
    window.ForgeBridge?.onReady?.();
  } catch (err) {
    window.ForgeBridge?.onWebGLFailed?.(String(err));
  }
}

window.Forge = {
  init(themeJson) {
    if (!renderer) {
      initScene(themeJson);
    }
  },
  update(stateJson) {
    const next = typeof stateJson === 'string' ? JSON.parse(stateJson) : stateJson;
    state = { ...state, ...next };
    if (state.stage !== lastStage) {
      lastStage = state.stage;
      kickIntensity = 1.0;
      spawnShockwave();
      triggerRipple(0, 0);
    }
    if (state.logSeq !== lastLogSeq) {
      lastLogSeq = state.logSeq;
      updateLogCards(state.log);
    }
    dirty = true;
  },
  setReducedMotion(flag) {
    reducedMotion = Boolean(flag);
    dirty = true;
  },
  triggerReveal() {
    if (revealing) return;
    revealing = true;
    revealStart = lastTime || 0.016;
    spawnShockwave();
    triggerRipple(0, 0);
    dirty = true;
  },
  triggerFailure() {
    state.phase = 'FAILED';
    document.body.classList.add('forge-failed');
    if (coreUniforms) {
      coreUniforms.uPower.value = 0.08;
    }
    dirty = true;
  },
  dispose() {
    disposed = true;
    cancelAnimationFrame(rafId);
    if (scene) {
      scene.traverse((obj) => {
        obj.geometry?.dispose?.();
        if (Array.isArray(obj.material)) {
          obj.material.forEach((m) => {
            m.map?.dispose?.();
            m.dispose?.();
          });
        } else if (obj.material) {
          obj.material.map?.dispose?.();
          obj.material.dispose?.();
        }
      });
    }
    composer?.dispose?.();
    renderer?.dispose?.();
    renderer?.domElement?.remove?.();
    renderer = null;
    scene = null;
    composer = null;
  },
};

initScene(null);
