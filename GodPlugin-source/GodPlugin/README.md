# GodPlugin 1.4 (Paper 26.2)

Build:  `gradle build` (JDK 25)  ->  `build/libs/GodPlugin-1.1.0.jar` into `plugins/`.
Upload the new **GodPack.zip** somewhere with a direct link and put it in `resource-pack.url`
(the sha1 in config.yml already matches this pack). The old pack will NOT work with layered mode.

## Commands (permission god.admin)
    /god spawn <god> [size]   starts the summoning ritual (size = blocks wide, or x2 = twice normal)
    /god size <god> [size]    show or change how big a spawned god is, live
    /god kill <god>           removes it (also cancels a ritual in progress)
    /god <god> say <text> the god says exactly that on the hotbar
    /god voice [status|download|reload]
    /god pack | /god reload
    /morph <player> <god> [size]   turn a player into a god (run it again to change the size)
    /unmorph <player>       turn them back

## Upgrading from 1.0/1.1
From 1.3 on the pack changed again, so kill and summon your gods again after updating.
Old config.yml files are never overwritten by an update, so 1.2 upgrades yours once: appearance becomes
`layered`, the pack hash is updated, and your responses.yml is backed up to responses.old.yml and replaced
by the bigger one. Then: upload the new GodPack.zip, point `resource-pack.url` at it, and
`/god kill <god>` + `/god spawn <god>` again (gods keep the look they were spawned with).

## Summon ritual
Particles in the god's colors circle the spot for 10 seconds (faster and tighter), explode, and the
god grows out of the blast. Tweak/disable under `summon:` in config.yml.

## 3D models
Each god is a set of real 3D item models: a body, two wings and a crowd of loose pieces (coins, gems,
hearts, sand timers, frames...). tools/slice_gods.py cuts the artwork apart and tools/build_3d.py turns every
piece into about 7,000-10,000 boxes per god on a fine grid, with a rounded depth profile (thin chains become
rods, big masses thick), a little relief taken from the art's own light and dark, and lighting baked into the
textures. Run slice_gods.py then build_3d.py [low|medium|high]; high is the default. tools/preview3d.py renders a quick preview:
`python3 tools/preview3d.py <pack dir> <resources dir> sloth out.png`.
In game the god turns to face the nearest player, the body breathes, wings swing on hinges, coins/gems/
hearts/sand timers spin as solid objects, frames and crowns rock, eyes pulse, and everything gets more
energetic when the god hears you. It also leans to look you in the eye, coins wobble as they spin, loose pieces drift, and glowing motes in the god's colors surround it (aura: in config.yml). `appearance: textures` = old flat picture, `blocks` = no pack.

## Voice chat
Install Simple Voice Chat (server plugin + players' mod), start the server, run `/god voice download`
once (about 40 MB English model, offline). Then just talk near a god. Only players within
`listen-radius` of a god are ever processed, nothing is stored, and chat is ignored unless you set
`chat.enabled: true`. Say a god's name to pick which one answers. Replies are on the hotbar and come from
responses.yml. Vosk is fetched by Paper at startup (`libraries:` in plugin.yml), so the server needs
internet the first time; it ships natives for Windows/Linux x64/macOS.
