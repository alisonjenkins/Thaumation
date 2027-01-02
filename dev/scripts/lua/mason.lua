-- Never stops: takes up the floor under it and lays it again. For measuring what golems cost that change the world.
local laps = 0
while true do
  if golem.digDown() and golem.placeDown() then laps = laps + 1 end
  if laps % 10 == 0 then say(laps) end
end
