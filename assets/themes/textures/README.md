# Optional texture references

No texture binaries are staged. The future themes should primarily use native vector/drawable surfaces and semantic colour tokens; textures are optional finishing material, not a dependency.

- **ambientCG** — https://ambientcg.com/ — the publisher states that downloadable assets are CC0 1.0 Universal: https://docs.ambientcg.com/license/

Potential use: a very subtle paper/fabric grain for Cute Mode mockups, or a restrained dark material reference for J.A.R.V.I.S. Do not ship high-resolution 2K/4K texture files as full-screen UI backgrounds. If one asset is chosen, acquire only that file, downscale/compress it, record its exact asset page and file checksum, and test memory use. A small native drawable or generated vector pattern is preferred when it looks equally good.

No background texture should reduce text contrast or become visual noise behind diagnostics, camera previews, calls, or permission prompts.
