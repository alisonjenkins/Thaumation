"""Writes the research, recipes and English text for playable 0.1. Run: python3 tools/build_playable01.py"""
import json, os
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'playable-0.1', 'src', 'main', 'resources')
T, M = 'thaumaturge:', 'thaumation:'
def put(path, obj):
    p = os.path.join(ROOT, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f: json.dump(obj, f, indent=2, ensure_ascii=False); f.write('\n')
def asp(**k): return [{'aspect': T + a, 'amount': n} for a, n in k.items()]
def phial(a): return {'items': [T + 'phial'], 'amount': 1, 'components': {T + 'aspects': asp(**{a: 10})}}
def know(kind, cat): return {'type': kind, 'category': cat, 'amount': 1}
def item(i): return {'items': [i], 'amount': 1}
lang = {}
def entry(name, category, title, texts, stages, **kw):
    key = 'research.thaumation.' + name
    lang[key + '.title'] = title
    for n, t in enumerate(texts): lang[f'{key}.stage_{n}'] = '<BR>'.join(t) if isinstance(t, list) else t
    assert len(texts) == len(stages)
    j = {'category': category, 'name': key + '.title', **kw}
    j['stages'] = [{'text': f'{key}.stage_{n}', **s} for n, s in enumerate(stages)]
    put(f'data/thaumation/thaumaturge/research_entry/{name}.json', j)

CAT = M + 'thaumation'
put('data/thaumation/thaumaturge/research_category/thaumation.json', {
    'required_research': M + 'unlock_thaumation',
    'formula': asp(motus=20, machina=15, ordo=10, vacuos=10, fabrico=5, permutatio=5, praecantatio=5),
    'icon': M + 'textures/research/cat_thaumation.png',
    'background': M + 'textures/gui/research_back_thaumation.png',
    'overlay_background': T + 'textures/gui/gui_research_back_over.png',
    'index': 0})
lang['research_category.thaumation.thaumation'] = 'Thaumation'

entry('unlock_thaumation', T + 'basics', 'Discovering Thaumation', [[
    "My laboratory runs on my own two feet. I carry crystals to the workbench, ingots to the crucible and the wrong jar to the right shelf, and by evening I have done more portering than thaumaturgy.",
    "Something I saw today may put an end to that. I left a phial uncorked beside an empty warded jar, and the essentia leaned. There was no draught in the room. It simply wanted to be in the jar.",
    "Every object I own has essentia bound up inside it. If the essentia can be made to lean, why should the object not lean as well?",
    "I should examine things that are always in motion, and things that hold nothing at all. I suspect that the answer lies somewhere between the two."],
    ["It works. It also took every button off my coat.",
    "An empty jar has a hunger for the essentia it was made to hold. The old texts call this §5suction§0, and I had always taken it for a peculiarity of jars. It is nothing of the kind. Give it Motus to set a thing moving and Vacuos to give the thing somewhere to go, and suction will take hold of the essentia within an object. The object, having little choice, follows.",
    "A feather crossed the room this way. So did a pickaxe. Neither was changed in the slightest. I have studied the pickaxe closely, and it still has my initials on the handle.",
    "Anyone can throw a pickaxe, of course. What matters is that nobody threw this one.",
    "I am calling this new discipline §5Thaumation§0: the art of work that carries on after I have left the room."]],
    [{'required_knowledge': [know('observation', T + 'basics')],
      'required_research': [T + 'scanned/aspect/thaumaturge/motus', T + 'scanned/aspect/thaumaturge/vacuos']}, {}],
    parents=[T + 'unlock_artifice', T + 'warded_jars'], siblings=[M + 'base_thaumation'], column=2, row=6,
    meta=['round', 'spiky'], icons=[M + 'textures/research/cat_thaumation.png'],
    note_aspects=asp(motus=3, vacuos=3, machina=2), complexity=1)

entry('base_thaumation', CAT, 'Basic Thaumation', [[
    "I am now ready to begin setting my laboratory in motion.",
    "I have pinned three rules above the workbench. I learned each of them the hard way.",
    "§lMatter follows its essentia.§r Draw the one and the other comes along, whole and unaltered.",
    "§lNothing moves for nothing.§r Work that I do with my own hands is free. Work that does itself must be paid for in vis or essentia.",
    "§lStrain becomes flux.§r Anything pushed too hard, or left out of balance, will foul the aura. The aura is slow to forgive."]],
    [{}], parents=[M + 'unlock_thaumation'], column=0, row=0, meta=['round', 'hidden'],
    icons=[M + 'textures/research/cat_thaumation.png'], note_aspects=asp(motus=3, ordo=2, machina=2), complexity=1)

entry('eddy_heart', CAT, 'The Eddy', [[
    "I own a great many chests. Somewhere inside them are four ingots of brass, and I have spent the better part of a morning not finding them.",
    "A Hungry Chest will gobble up anything that touches it, but then it shuts its lid and keeps its secrets like any other box. It has the appetite. What it lacks is the decency to leave things where I can see them.",
    "Suppose that there were no chest around the hunger. Things would fall inwards, miss, and go around again, just as leaves do where a stream turns back on itself. A thing that never finishes falling has no need of a shelf.",
    "I will have to take a Hungry Chest to pieces to be sure. I will also need some Motus to stir whatever I find inside."],
    ["The hunger can be lifted out whole. Without its walls it howls a little, but it holds together.",
    "It cannot be kept that way by arcane crafting alone, as it eats whatever I build to contain it. If it were infused with enough Motus and Vacuos, however, it should feed on its own turning and leave my furniture alone.",
    "I have drawn up plans for an §5Eddy Heart§0. My first attempt threw half of its ingredients at me, because I began the moment that the altar woke. An altar wants a minute or so to settle first. Skulls set in matching pairs on either side of it would steady it further.",
    "Before I place the Heart, I shall move anything breakable out of the room."],
    ["It hangs in the middle of the room, and everything I give it goes round and round. I have done no other work today.",
    "If I click on the Heart while holding something, the storm takes it from my hand. If I click with an empty hand, the storm slows enough for me to call for a thing by name and take out as much of it as I need. Hands cost nothing. The storm asks no vis or essentia for this.",
    "Nothing I put in is altered, and nothing is hidden away in some other place. What I see turning is what I own.<PAGE>The Eddy does have its limits, and there are two of them. It can only keep track of so many different kinds of thing, and it can only carry so much in all. The Heart will show me how near I am to each.",
    "It is particular about kinds. Two swords are the same to it only if they are the same in every respect, down to the last scratch and enchantment. A heap of old swords will tire it sooner than a mountain of cobblestone.",
    "When it can hold no more, it takes no more. It has never dropped a thing that I gave it. The Heart cannot be broken while there is anything in its care, and explosions do not trouble it. I tested this with rather more gunpowder than I had intended.",
    "Left to itself the storm does tend to stray. I wonder if it would carry more if it had something to hold on to?"]],
    [{'obtain': [item(T + 'hungry_chest'), phial('motus')],
      'required_knowledge': [know('observation', CAT), know('theory', CAT)]},
     {'recipes': [M + 'infusion/eddy_heart'], 'craft': [item(M + 'eddy_heart')]},
     {'recipes': [M + 'infusion/eddy_heart']}],
    parents=[M + 'base_thaumation', T + 'infusion', T + 'hungry_chest'], column=0, row=2, meta=['spiky'],
    icons=[M + 'eddy_heart'], note_aspects=asp(motus=6, vacuos=6, desiderium=3), complexity=2)

entry('brass_mooring', CAT, 'Brass Moorings', [[
    "The Eddy strays. When it has a lot to carry it leans and shudders, and past a certain point it will take nothing more. I do not believe that it is weak. I believe that it has nothing to hold on to.",
    "A boat in a current needs a mooring. So, I suspect, does a current.",
    "Brass does not mind being near essentia, and a warded jar will hold a great deal of it without complaint. That gives me the post and the anchor. The question is what to fill it with.",
    "Ordo might teach the storm to keep its contents straight. Vacuos might simply give it more room. I should test a sample of each."],
    ["Both of them work, and they do quite different things.",
    "I have designed a brass post with a warded jar at its core. When I set it in clear space near the Heart it throws out a line to the storm, and the whole room seems to let out its breath.",
    "A Mooring does nothing until it is filled. It drinks one full jar of essentia, once, and what I choose decides what it will do:",
    "§6Ordo§0 lets the storm keep track of more kinds of thing.",
    "§6Vacuos§0 gives it room for more things in all.<PAGE>The essentia binds itself to the brass and will not come out again, so I should choose with care.",
    "An Eddy will accept four Moorings and no more. I can take one down, but not while the storm is making use of it. It will not let go of the post until I have taken out enough to manage without. I find that considerate.",
    "Brass will serve for now. I have a feeling that a larger storm would pull it straight out of the floor."]],
    [{'obtain': [phial('ordo'), phial('vacuos')], 'required_knowledge': [know('observation', CAT)]},
     {'recipes': [M + 'arcane_workbench/brass_mooring']}],
    parents=[M + 'eddy_heart', T + 'warded_jars'], column=2, row=3, icons=[M + 'brass_mooring'],
    note_aspects=asp(ordo=4, metallum=3, vinculum=3), complexity=1)

put('data/thaumation/recipe/infusion/eddy_heart.json', {
    'type': T + 'infusion', 'category': 'misc', 'catalyst': {'item': T + 'hungry_chest'},
    'components': [{'tag': 'c:plates/brass'}, {'tag': T + 'nitors'}, {'tag': 'c:plates/brass'}, {'tag': 'c:gems/quicksilver'}] * 2,
    'aspects': asp(motus=50, vacuos=50, desiderium=25), 'instability': 2,
    'result': {'id': M + 'eddy_heart', 'count': 1}, 'research': {'entry': M + 'eddy_heart', 'stage': 1}})
put('data/thaumation/recipe/arcane_workbench/brass_mooring.json', {
    'type': T + 'arcane_workbench_shaped', 'vis': 50, 'crystals': asp(ordo=1, aer=1),
    'pattern': [' B ', 'BJB', 'WSW'],
    'key': {'B': {'tag': 'c:plates/brass'}, 'J': {'item': T + 'jar_normal'},
            'W': {'tag': 'c:planks/greatwood'}, 'S': {'item': T + 'stone_arcane'}},
    'result': {'id': M + 'brass_mooring', 'count': 1}, 'research': {'entry': M + 'brass_mooring'}})

lang.update({
    'block.thaumation.eddy_heart': 'Eddy Heart', 'block.thaumation.brass_mooring': 'Brass Mooring',
    'tooltip.thaumation.eddy_heart': 'It tugs at your sleeves',
    'tooltip.thaumation.brass_mooring': 'Needs one full jar of Ordo or Vacuos',
    'screen.thaumation.eddy_heart': 'The Eddy',
    'screen.thaumation.search': 'Call for...',
    'screen.thaumation.kinds': '%1$s of %2$s kinds',
    'screen.thaumation.amount': '%1$s of %2$s in all',
    'message.thaumation.eddy.full_kinds': 'The storm cannot keep track of another kind of thing',
    'message.thaumation.eddy.full_amount': 'The storm can carry no more',
    'message.thaumation.eddy.not_empty': 'The Heart will not break while the storm has things in its care',
    'message.thaumation.mooring.in_use': 'The storm will not let go of this Mooring yet',
    'message.thaumation.mooring.too_many': 'The storm has no line to spare for another Mooring',
    'message.thaumation.mooring.no_heart': 'There is no storm near enough to moor',
    'message.thaumation.mooring.obstructed': 'The Mooring has no clear line to the Heart',
    'message.thaumation.mooring.wrong_essentia': 'The brass has no use for this essentia',
    'message.thaumation.mooring.filled': 'The Mooring has drunk its fill',
    # Written by the build thread, checked against the constitution
    'tooltip.thaumation.brass_mooring.ordo': 'It has drunk %s Ordo',
    'tooltip.thaumation.brass_mooring.vacuos': 'It has drunk %s Vacuos',
    'screen.thaumation.held': 'The storm holds %s',
    'message.thaumation.mooring.drinking': 'The Mooring has drunk %1$s of %2$s',
    'item.thaumation.eddy_heart.packed': 'A storm is folded up inside: %1$s in all, of %2$s kinds',
    'commands.thaumation.cleared': 'The storm is empty',
    'commands.thaumation.filled': 'Gave the storm %s kinds of thing',
    'commands.thaumation.no_storm': 'There is no storm there'})
put('assets/thaumation/lang/en_us.json', lang)
