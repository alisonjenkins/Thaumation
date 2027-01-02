-- Never stops: back and forth, a dig and a brick at either end. What a busy golem costs.
while true do
  for i = 1, 4 do golem.forward() end
  golem.turnRight() golem.turnRight()
  golem.detect() golem.inspectDown()
end
