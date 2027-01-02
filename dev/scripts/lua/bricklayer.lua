-- Walks a line, digs the floor up behind it and lays bricks in its place.
golem.select(2)
for i = 1, 12 do
  golem.select(1)
  say("dig", golem.digDown())
  golem.select(2)
  say("lay", golem.placeDown())
  say("go", golem.forward())
end
say("end")
