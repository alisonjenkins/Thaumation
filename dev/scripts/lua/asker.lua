-- Asks a storm the same thing, over and over, as fast as it is answered. The word in the file "mode" says what. For measuring.
local storm = require("thaumation.storm")
local does = {
  count = function() return storm.count("minecraft:stone") end,
  find = function() return storm.find() end,
  named = function() return storm.find({name = "wool"}) end,
  aspect = function() return storm.find({aspect = "ignis"}) end,
}
does.both = function() does.count() return does.find() end
-- As many at once as a mind can think of.
does.crowd = function()
  local all = {}
  for i = 1, 16 do all[i] = does.find end
  parallel.waitForAll(table.unpack(all))
  return true
end
local asked, why = 0, nil
while true do
  local f = fs.open("mode", "r")
  local act = f and does[f.readAll()]
  if f then f.close() end
  if act then
    for _ = 1, 20 do
      local answer
      answer, why = act()
      if answer then asked = asked + 1 why = nil end
    end
  else
    sleep(0.05)
  end
  f = fs.open("asked", "w") f.write(asked .. " " .. tostring(why)) f.close()
end
