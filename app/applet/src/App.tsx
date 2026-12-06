import React from 'react';

export default function App() {
  return (
    <div className="min-h-screen bg-zinc-950 text-zinc-100 flex flex-col items-center justify-center p-6">
      <div className="max-w-xl w-full bg-zinc-900 border border-zinc-800 rounded-xl p-8 shadow-2xl text-center">
        <h1 className="text-3xl font-bold tracking-tight text-emerald-400 mb-2">RTConfig 1.8.9 Forge</h1>
        <p className="text-zinc-400 text-sm mb-6">Minecraft 1.8.9 Forge Mod Config & Advanced Modules Suite</p>
        <div className="bg-zinc-950 rounded-lg p-4 text-left font-mono text-xs text-zinc-300 border border-zinc-800 mb-6 space-y-1">
          <div>Status: <span className="text-emerald-400">Ready & Built (v0.2.2-alpha238)</span></div>
          <div>Modules: HUD, Chat Binds (GL/GG), Chunk Animator Unload Reversal, F11 ScaledResolution Scaling, NanoVG Blending Fix</div>
        </div>
        <div className="text-xs text-zinc-500">
          RTConfig mod toolkit loaded successfully.
        </div>
      </div>
    </div>
  );
}
