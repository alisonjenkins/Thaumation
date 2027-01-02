-- Never stops: back and forth, with a look around at either end. For measuring what a busy golem costs.
while true do
  for i = 1, 4 do golem.forward() end
  golem.turnRight() golem.turnRight()
  golem.detect() golem.inspectDown()
end
