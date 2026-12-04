-- Этап G0: разведка заряженного удара.
--
-- Отвечает на главный вопрос: срабатывает ли ванильный удар в момент НАЖАТИЯ ЛКМ
-- (тогда для заряда нужен патч движка) или его можно задержать до отпускания.
-- Всё пишется в консоль с префиксом [PZPlus]: время нажатия, удара, отпускания,
-- урон и зону попадания.
--
-- Экспериментальный добавочный урон от заряда (G1) включается в PZPlus.Config.
require "PZPlus/PZPlus_Core"

local st = {
    down = false,
    pressAt = 0,
    swingAt = nil,
    swingHoldMs = 0,   -- сколько держали ЛКМ к моменту удара
    lastHoldMs = 0,    -- сколько держали к моменту отпускания
}

local function lmbDown()
    if isMouseButtonDown then return isMouseButtonDown(0) end
    return false
end

local function charge01(holdMs)
    local cfg = PZPlus.Config
    if holdMs < cfg.chargeThresholdMs then return 0 end
    local c = (holdMs - cfg.chargeThresholdMs) / (cfg.fullChargeMs - cfg.chargeThresholdMs)
    if c > 1 then c = 1 end
    return c
end

local function currentHoldMs()
    if not st.down then return 0 end
    return PZPlus.nowMs() - st.pressAt
end

local function onTick()
    local player = getPlayer()
    if not player then return end
    local down = lmbDown()
    if down and not st.down then
        st.down = true
        st.pressAt = PZPlus.nowMs()
        st.swingAt = nil
    elseif not down and st.down then
        st.down = false
        st.lastHoldMs = PZPlus.nowMs() - st.pressAt
        local swingInfo = "no swing"
        if st.swingAt then
            local rel = st.swingAt - st.pressAt
            swingInfo = "swing at +" .. rel .. " ms (" .. (rel <= st.lastHoldMs and "BEFORE release" or "after release") .. ")"
        end
        PZPlus.log(string.format("LMB released after %d ms, %s", st.lastHoldMs, swingInfo))
    end
end

local function onWeaponSwing(character, weapon)
    if character ~= getPlayer() then return end
    st.swingAt = PZPlus.nowMs()
    st.swingHoldMs = currentHoldMs()
    PZPlus.log(string.format("swing: %s, LMB down=%s, held %d ms, charge %.0f%%",
        weapon and weapon:getType() or "?", tostring(st.down), st.swingHoldMs, charge01(st.swingHoldMs) * 100))
end

local function onWeaponHitCharacter(attacker, target, weapon, damage)
    if attacker ~= getPlayer() then return end
    local c = charge01(st.swingHoldMs)
    local msg = string.format("hit: damage %.3f, target hp %.3f", damage or 0, target:getHealth())
    if PZPlus.Config.experimentalChargedDamage and c > 0 and damage then
        local bonus = damage * PZPlus.Config.maxChargeBonus * c
        target:setHealth(math.max(0, target:getHealth() - bonus))
        msg = msg .. string.format(", charged bonus +%.3f (charge %.0f%%)", bonus, c * 100)
    end
    PZPlus.log(msg)
end

local function onHitZombie(zombie, attacker, bodyPartType, weapon)
    if attacker ~= getPlayer() then return end
    PZPlus.log("hit zombie in " .. tostring(bodyPartType))
end

local function onPostUIDraw()
    if not PZPlus.Config.debugOverlay or not getPlayer() then return end
    local hold = st.down and currentHoldMs() or st.lastHoldMs
    local text = string.format("PZ+ %s | engine: %s | LMB %d ms | charge %3.0f%%",
        PZPlus.VERSION, PZPlus.hasEngine() and "ON" or "off", hold, charge01(hold) * 100)
    pcall(function()
        getTextManager():DrawString(UIFont.Small, 20, 60, text, 1, 1, 1, 0.85)
    end)
end

local function add(event, fn)
    if Events[event] then
        Events[event].Add(fn)
    else
        PZPlus.log("event " .. event .. " not found in this game version")
    end
end

add("OnTick", onTick)
add("OnWeaponSwing", onWeaponSwing)
add("OnWeaponHitCharacter", onWeaponHitCharacter)
add("OnHitZombie", onHitZombie)
add("OnPostUIDraw", onPostUIDraw)
