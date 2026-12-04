-- Пишет в консоль, запущен ли патч движка. Смотреть в ~/Zomboid/console.txt.
require "PZPlus/PZPlus_Core"

local function report()
    local e = PZPlus.detectEngine()
    if e.loaded then
        PZPlus.log("engine patch ON, agent " .. tostring(e.version) .. " via " .. e.source .. " | " .. tostring(e.summary))
    else
        PZPlus.log("engine patch OFF (pure Lua mode). Run install script to enable pzplus-agent.jar")
    end
end

Events.OnGameStart.Add(report)
