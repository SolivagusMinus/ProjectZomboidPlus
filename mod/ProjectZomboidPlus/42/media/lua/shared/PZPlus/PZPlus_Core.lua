-- PZPlus: общие функции, настройки и проверка патча движка.
PZPlus = PZPlus or {}
PZPlus.VERSION = "0.1.0"

PZPlus.Config = {
    debugOverlay = true,           -- текст в углу экрана: движок, удержание ЛКМ, заряд
    chargeThresholdMs = 150,       -- короче — обычный ванильный удар
    fullChargeMs = 1400,           -- полный заряд
    experimentalChargedDamage = false, -- G1: добавочный урон от заряда (включать после проверки G0)
    maxChargeBonus = 1.5,          -- полный заряд = урон x (1 + 1.5)
}

function PZPlus.log(msg)
    print("[PZPlus] " .. tostring(msg))
    if PZPlus.engine and PZPlus.engine.source == "bridge" then
        pcall(function() PZPlusEngine.log(tostring(msg)) end)
    end
end

-- Время в мс (реальное, не игровое).
function PZPlus.nowMs()
    if getTimestampMs then return getTimestampMs() end
    return os.time() * 1000
end

PZPlus.engine = { loaded = false, source = "none", version = nil, summary = "" }

-- Проверяет, запущена ли игра с pzplus-agent.jar.
-- 1) Мост: класс PZPlusEngine виден из Lua (патч lua-bridge сработал).
-- 2) Запасной путь: агент пишет ~/Zomboid/Lua/pzplus/engine_status.txt.
function PZPlus.detectEngine()
    local e = { loaded = false, source = "none", version = nil, summary = "" }

    if PZPlusEngine ~= nil then
        local ok, loaded = pcall(function() return PZPlusEngine.isLoaded() end)
        if ok and loaded then
            e.loaded = true
            e.source = "bridge"
            e.version = PZPlusEngine.getVersion()
            e.summary = PZPlusEngine.getPatchSummary()
            PZPlus.engine = e
            return e
        end
    end

    if getFileReader then
        local ok, reader = pcall(getFileReader, "pzplus/engine_status.txt", false)
        if ok and reader then
            local parts = {}
            local line = reader:readLine()
            while line do
                local k, v = string.match(line, "^([^=]+)=(.*)$")
                if k == "loaded" and v == "true" then e.loaded = true end
                if k == "version" then e.version = v end
                if k and string.sub(k, 1, 6) == "patch." then table.insert(parts, string.sub(k, 7) .. "=" .. v) end
                line = reader:readLine()
            end
            reader:close()
            if e.loaded then
                e.source = "status-file"
                e.summary = table.concat(parts, "; ")
            end
        end
    end

    PZPlus.engine = e
    return e
end

function PZPlus.hasEngine()
    return PZPlus.engine.loaded
end

PZPlus.detectEngine()
