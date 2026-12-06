#!/usr/bin/env python3
"""Builds responses.yml: keeps the original triggers of each god and adds many more topics."""
import yaml, sys
src, dst = sys.argv[1], sys.argv[2]
base = yaml.safe_load(open(src))

G = ['envy','greed','wrath','lust','gluttony','pride','sloth']
T = []   # (name, keywords, {god:[replies]})
def t(name, kws, **r): T.append((name, kws, r))

# ---- specific phrases first
t('who_made', ["who made you","who created you","who built you","creator","your maker","who owns you","who is your master"],
  envy=["Someone made me, and they got to keep the credit. Typical.","I do not remember being made. I only remember wanting.","Ask who made you instead, {player}. Mine is the better story."],
  greed=["I was not made. I was accumulated.","My maker owes me a fortune in royalties.","Creation is a debt. I collect on it."],
  wrath=["Nobody made me. I tore myself out of the dark.","My maker? Ask them to meet me. I'd like a word.","Made in fury. Assembled in rage."],
  lust=["Something beautiful wanted to be loved, {player}. That something is me.","I was desired into being, darling.","Oh, my maker adores me. Everyone does."],
  gluttony=["Born hungry. Never stopped. Hm, what's for dinner?","A big pot, a long spoon, and a lot of wanting. That's my recipe.","My maker left me with an appetite. I forgave them."],
  pride=["I was not made. I was inevitable.","Creators fade. I remain.","Kneel before asking. Then ask again."],
  sloth=["...Somebody. Long ago. I forget.","Made? Mm. I think I was just... left here.","Too tired to remember. Ask later."])
t('hear_me', ["can you hear me","do you hear me","are you listening","are you there","hello is anyone there","you there","hear me"],
  envy=["I hear everything, {player}. Especially what others are saying about you.","Loud and clear. I wish my voice carried like yours.","I am always listening. It is my favorite way of watching."],
  greed=["Every word. I keep them all.","I hear you. That will be one coin per word.","Yes. Speak up, I only buy valuable sentences."],
  wrath=["I HEAR YOU. Stop shouting. Or keep shouting. I like it.","Yes. Say something worth hearing.","Every word, {player}. Choose them carefully."],
  lust=["Mmm, I hear you perfectly. Come closer anyway.","Your voice is lovely, {player}. Keep going.","I'm all ears. Among other things."],
  gluttony=["I hear you! Is that a snack I smell?","Loud and clear, friend! Say something delicious.","Yes yes, I'm listening! Chewing and listening."],
  pride=["Naturally. Everything within my sight is within my hearing.","I hear you. Be honored.","Speak. I will decide whether it was worth hearing."],
  sloth=["...mm. Yes. Slowly. I hear you.","Zzz... huh? Oh. Yes. I'm here.","I hear you. I'm just taking my time answering."])
t('can_do', ["what can you do","your powers","your abilities","show me something","do a trick","what are you capable"],
  envy=["I can make you want what you can't have. Currently, it's working.","I can look at what you own until you hate it.","I can do anything, as long as someone else did it first."],
  greed=["I can make anything mine. Try me.","I can price a soul to the decimal.","I can take. That is all talent I need."],
  wrath=["I can end things. Loudly.","I can make the ground remember my name.","Ask nicely and I'll show you. Ask rudely and I'll show you faster."],
  lust=["Oh, {player}, I can make you forget your own name.","I can make anyone stay a little longer than they meant to.","A lot. Shall I demonstrate? Slowly?"],
  gluttony=["I can eat a mountain. Twice. Show me a mountain!","I can turn any room into a feast. Or into me eating the room.","I can taste a lie from across the world. This one tastes like cinnamon."],
  pride=["I can do everything better than you can imagine.","I can make kings forget they were kings.","Why demonstrate? You should simply believe."],
  sloth=["I can... nap. Spectacularly.","I can do a lot. Tomorrow.","I can make time slow down. It's mostly just me."])
t('how_are_you', ["how are you","how are you doing","how do you feel","are you okay","are you ok","whats up","what's up","how is it going","how are things","you good"],
  envy=["Fine. Better than you, probably. Everyone is.","I feel a green ache. Same as always, thank you for asking.","Wonderful, as long as you tell me about your day. I'll be envious."],
  greed=["Rich. And getting richer, now that you've asked.","Never enough, {player}. Never enough.","Counting. Always counting."],
  wrath=["Furious. As usual. Thanks for asking.","Fine. Someone will pay for that, but fine.","I'm calm. This is my calm face."],
  lust=["Wonderful now that you're here, darling.","Restless. Warm. A little bored of being alone with myself.","Better when you speak to me like that."],
  gluttony=["Hungry! But happy! Those go together!","Full. No wait. Empty again. Wonderful!","Great! How are YOU? Have you eaten?"],
  pride=["Magnificent. Obviously.","I'm splendid. You may admire it.","Flawless, as always. How kind of you to ask."],
  sloth=["...tired. But okay.","Mm. Fine. Is it already tomorrow?","Slow. Which is the best way to be."])
t('greet_time', ["good morning","good night","goodnight","good afternoon","good evening","morning","evening"],
  envy=["Morning, {player}. Someone else's morning is probably nicer.","Good night. Dream of me. Don't dream of someone else.","A fine day. I resent it."],
  greed=["Good day. The sun costs nothing, which offends me.","Night already? Fewer hours to profit.","Greetings, {player}. Another day, another fortune."],
  wrath=["Is it morning? Then someone is about to annoy me.","Good night. Don't wake me.","Fine day. I'll ruin it later."],
  lust=["Good morning, gorgeous.","Goodnight, {player}. Sweet dreams. I'll be in them.","Oh, is it evening? How cozy."],
  gluttony=["Good morning! Breakfast time!","Good night! Don't forget a midnight snack.","Afternoon! That means lunch, or second lunch!"],
  pride=["Good day. The world is lucky to have me in it.","Sleep well. Admire me in your dreams.","Greetings. You may begin your day."],
  sloth=["Morning... ugh. So early.","Goodnight. Finally.","...day? Night? Same thing. Yawn."])
t('joke', ["joke","tell me a joke","make me laugh","funny","laugh","say something funny","lol","haha"],
  envy=["Your life. No wait, that's not a joke, that's an inspiration. Ugh.","What do you call someone with everything? Not me. That's the joke.","I'd tell you a joke, but you'd laugh louder than me."],
  greed=["Why did the god cross the road? To tax the other side.","I have a joke, but it costs two diamonds.","Free comedy? That's the real punchline."],
  wrath=["Joke? ...The joke is whoever made me angry today.","Ha. Ha. Hah. See? I laughed. Now be quiet.","You want funny? Watch me throw something."],
  lust=["I'd tell you a joke, but I prefer flirting. Funnier results.","What did the god say to the blushing player? Nothing. They were speechless.","Laugh for me, {player}. I like the sound."],
  gluttony=["What's a god's favorite dessert? Anything! Hahaha!","I'd tell you a joke but it's about food and I'd get distracted.","Knock knock! Who's there? Cake! Cake who? CAKE ME NOW!"],
  pride=["I don't make jokes. I AM the occasion people laugh at joyfully.","Humor is for those who need it. I merely smile. Observe.","Here's a joke: someone thinks they're better than me."],
  sloth=["Why did the sloth... zzz... oh. Forgot.","A joke? Too much effort. ...Ha.","Funny? Hm. Sleeping. That's funny."])
t('secret', ["secret","tell me a secret","a secret","truth","confess","confession","hidden"],
  envy=["My secret: I've envied you since you walked in.","I would tell you, but you'd want it for yourself.","Secrets are just things others have that I don't."],
  greed=["Secrets sell very well. What's yours worth?","I know where every treasure is buried. You'll never know where.","I'd tell you, but information is currency."],
  wrath=["My secret: I'm angry. There. Satisfied?","I know every grudge by name. That's all you need to know.","No secrets. Only fury. Out in the open."],
  lust=["A secret? Come closer and I might whisper one.","Mine are... delicious. Yours are better.","I only share secrets with those who stay till morning."],
  gluttony=["Between us? I've been eating the decorations.","The secret ingredient is always more butter!","I know where the pantry is hidden. Don't tell."],
  pride=["I have no secrets. Only things beneath your attention.","The secret is that I'm right about everything.","You are not ready for my truths."],
  sloth=["Secret... mm. I forgot it. Maybe I was asleep.","My secret is I don't do anything. ...Shh.","I'd tell you, but I'd have to stay awake."])
t('want', ["what do you want","your desire","what do you desire","your goal","your purpose","why are you here","what is your wish","your dream"],
  envy=["What you have. All of it. Gently, over time.","I want to stop wanting. But everyone else seems to have that already.","I want to be you. For five minutes. Then someone else."],
  greed=["More. There. Simple.","Everything in sight. And what is just beyond sight.","I want you to give me what I ask. Starting with your attention."],
  wrath=["I want everyone to listen, then flinch.","I want somebody to pay. I haven't decided who yet.","Peace. After a satisfying amount of destruction."],
  lust=["You. Or someone like you. Or someone more like you.","I want to be wanted, {player}. Loudly. Constantly.","To feel something that lasts longer than a night."],
  gluttony=["Dinner! And then dessert! And then dinner again!","I want a table so long it never ends.","One more bite. Always one more."],
  pride=["Recognition. Properly deserved.","I want the world to say my name correctly.","Nothing. I already am everything. Obviously."],
  sloth=["To lie down. For a few centuries.","Nothing. That's the dream.","Quiet. And a pillow. Mm."])
# ---- topics
t('love', ["love","i love you","like you","you are beautiful","beautiful","pretty","handsome","cute","gorgeous","adore","crush"],
  envy=["Love me? Then stop looking at anyone else.","Everyone loves what they cannot keep.","Sweet. Say it to me again. Then say it less to everyone else."],
  greed=["Love? Is that something I can store?","I'll accept your love. And any gifts that come with it.","You love me. I love gold. Let's both be happy."],
  wrath=["Love? ...Hmph. Don't make me soft.","Careful. Love and rage are the same fire.","...Thank you. Don't tell anyone."],
  lust=["Oh, {player}. Say it again, slower.","You flatter me. Don't stop.","I know, darling. I make it very easy."],
  gluttony=["Aww! I love you too! Share your fries?","I love everyone who feeds me!","Love is best served warm with gravy!"],
  pride=["Of course you do. Everyone should.","Your admiration is noted. Continue.","You have excellent taste."],
  sloth=["Aww. ...That's nice. Hold on, I'm blushing slowly.","Love is exhausting. But... okay.","Mm. Thank you. I love you too. Zzz."])
t('hate', ["hate","i hate you","ugly","stupid","you suck","useless","idiot","dumb","trash","worthless","bad god","terrible","annoying","shut up"],
  envy=["Hate? That's just envy that forgot its manners.","Say it louder. I like when people can't ignore me.","Go on. Hate me. It means I matter."],
  greed=["Hate is free. My opinion of you isn't.","Insults are cheap. Like you.","Rude. I'll add it to your tab."],
  wrath=["WHAT did you just say?!","Say that again. I DARE you.","You have a rare talent for choosing the worst moment."],
  lust=["Mm, such passion. Sure it's hate?","Spicy. I'm intrigued.","You're adorable when you're angry."],
  gluttony=["Aw. Do you need a snack? You sound hangry.","Hate is bitter. Have some cake.","Rude! But I forgive you for a sandwich."],
  pride=["Hatred is just admiration with bad posture.","How tragic. You wanted to impress me.","Noted. And thoroughly dismissed."],
  sloth=["...okay. I don't have the energy to argue.","Mm. Sorry. Eh.","You hate me? That's a lot of effort. Respect."])
t('fight', ["kill","fight","attack","destroy","war","battle","stab","punch","duel","combat","smash","murder","slay"],
  envy=["Violence is just jealousy with a sword.","I'd rather watch you two fight. And take the loser's things.","Fight them? Why not become them."],
  greed=["Fighting is expensive. Let others bleed. I'll bill the winner.","What's the prize? I only fight for a prize.","Kill them? Fine. Then give me their stuff."],
  wrath=["YES. Finally somebody speaks my language.","Name the target. I'll supply the rage.","Fight! Break! Burn! Make it loud!"],
  lust=["Violence? How uncouth. Seduction wins more battles.","Do you have to fight, darling? Stay with me instead.","A fight? Hm, I like it when you're fierce."],
  gluttony=["Fight after dinner. Never on an empty stomach.","Smash first, eat later. Or reverse. I'm flexible.","If you win, can I eat the loser's loot? ...Food!"],
  pride=["Only the weak must fight. The great simply are.","A duel? Against me? Adorable.","Your battle is beneath me. Do carry on."],
  sloth=["Fight? Mm. Do it quietly, please.","I'll cheer. From here. Sitting.","Wake me when it's over."])
t('power', ["power","strong","strongest","powerful","stronger","mighty","strength","invincible","overpowered","op"],
  envy=["Power is just having what others are still desiring.","I'm not the strongest. I just want to be.","The strong never notice how they're envied."],
  greed=["Power is gold with better lighting.","I buy power. It always sells out.","Strongest? I own the one who is."],
  wrath=["Power is rage with a purpose.","I am the strongest. Argue and see.","Strength is what's left when everyone's afraid."],
  lust=["Power is attractive, {player}. Especially yours.","The strongest thing is wanting. And being wanted.","Strong? Darling, I can make a king crawl."],
  gluttony=["The strongest thing I know is a really good soup.","Strong? Eating makes me stronger!","Power is a full stomach and an empty plate."],
  pride=["I am the strongest. This isn't an opinion.","Power flows to me, as it should.","You are mighty. I am inevitable."],
  sloth=["Strong? Mm. Only when I'm already rested.","Power is overrated. So is standing.","I'm powerful. Dormant, but powerful."])
t('gold', ["gold","money","rich","diamond","diamonds","treasure","emerald","emeralds","netherite","coins","coin","wealth","loot","expensive","pay"],
  envy=["Your treasure looks better on you. Let me hold it.","Rich? Then why do I still feel empty?","Show me what you've got. I'll tell you what I want."],
  greed=["Did someone say GOLD?","Show me. Slowly. Don't drop any.","Everything has a price. What's yours?"],
  wrath=["Money. Hmph. Doesn't stop the screaming.","Gold melts. Anger doesn't.","You can't buy my calm. I tried."],
  lust=["Diamonds? Darling, how thoughtful. Put them on the table.","Wealth looks so good on you.","I prefer gifts that sparkle. And ones that whisper."],
  gluttony=["Gold? Can I eat it? Is it chocolate?","Money buys food. Therefore money is lovely.","Diamonds are hard. I tried chewing them. Awful."],
  pride=["Treasure is merely a reflection of its owner. So I have the best.","Gold suits me. It suits everything I touch.","Wealth is a crown. I only wear the finest."],
  sloth=["Money? Too much effort to count it.","Gold is heavy. I'd rather not.","Treasure... somebody else can carry it to me."])
t('food', ["food","hungry","eat","eating","cake","dinner","pizza","steak","bread","cookie","cookies","lunch","breakfast","pie","dessert","snack","delicious","hungry"],
  envy=["Your plate looks fuller than mine. Funny, that.","Share your meal. Please. I'll envy it anyway.","I'm not hungry. Just resentful of everyone eating."],
  greed=["Food? I'll buy the restaurant. Then the farm.","A feast costs a lot. I'll keep the leftovers.","Eating is just spending, but edible."],
  wrath=["Food? Fine. Feed me before I say something regrettable.","Hungry and angry. Dangerous.","Bring a steak. Then step back."],
  lust=["A candlelit dinner? How lovely. For two.","Feed me grapes, darling.","Taste is such a divine sense. Savor it."],
  gluttony=["FOOD?! WHERE?!","Yes! Yes! More! Cake! Steak! Pizza! All!","Oh, {player}, you're speaking my love language!"],
  pride=["I dine only on the finest. Naturally.","A meal worth my time must be a feast worth recording.","Bring me something worthy of me."],
  sloth=["Food? Bring it to me. I'll eat when it arrives.","Eat... then sleep. That's the plan.","Mm. Soup. Without moving."])
t('sleep', ["sleep","tired","bed","nap","dream","dreams","rest","sleepy","insomnia","pillow","yawn","exhausted","relax"],
  envy=["I never sleep. Others have too much to be wanting.","Dreams are where everyone gets what I can't.","Go on, rest. I'll stay up and wish I was you."],
  greed=["Sleep is time spent not earning.","Rest, then. I'll count your money while you're gone.","Dreams are free. Which is suspicious."],
  wrath=["Rest? I can't. Too many things deserve to be hated.","Sleep. Wake up better. Or worse. Either is fine.","I tried sleeping. A noise ruined it. I ruined the noise."],
  lust=["Come rest with me, darling.","Dreams are just desires wearing pajamas.","Sleep? When there are so many better things to do?"],
  gluttony=["Sleep after supper. Always.","I dream of buffets. Endless ones.","Nap time! With a snack!"],
  pride=["I don't need rest. But I understand that you do.","Sleep, mortal. I'll watch over your lesser dreams.","Dreams? I dream only of my own magnificence."],
  sloth=["Finally. Someone who gets me.","Yes. Sleep. Now. Please.","Mm... bed... best invention... zzz."])
t('sin', ["sin","sins","pray","prayer","worship","bless","blessing","holy","heaven","hell","demon","devil","angel","religion","forgive me","divine","sacred"],
  envy=["I'm one of the seven. You may call me a sin. I call me a longing.","Pray to me and I'll want your prayers for myself.","Heaven? Hell? I resent both for being nicer than here."],
  greed=["Pray to me, and leave an offering.","Heaven has golden roads. Wasted on angels.","Sin? Sin is just ambition with a bad reputation."],
  wrath=["Hell? I've been. It was too quiet.","Pray if you want. I'm listening. Angrily.","Sins are just feelings with better PR."],
  lust=["Sinful? Delightfully. Do pray, I like to hear you beg.","Heaven is overrated. The fun is down here.","Bless me, {player}. Then un-bless me."],
  gluttony=["The sin I love most is seconds.","Heaven? Is there dessert? Then maybe.","Hell serves nothing. That's why I left."],
  pride=["Worship me. It's what you're here to do.","I am the first among sins, and the best.","Heaven would be lucky to have me."],
  sloth=["Pray quietly. I'm resting.","Sin? Too tiring. I just lie here.","Heaven, hell... too far to walk."])
t('game', ["minecraft","server","game","world","creeper","zombie","enderman","dragon","herobrine","steve","nether","end","villager","pickaxe","sword","diamond sword","build","mining","mine"],
  envy=["Everyone in this world has a nicer base than me.","Villagers are lucky. They have houses.","The dragon has a nice nest. I want it."],
  greed=["Mining? Good. Bring me everything you dig up.","Villagers trade fairly. I trade unfairly.","This world is a vault. I'm the key."],
  wrath=["Creepers! Zombies! Endermen! Let them come.","I'd fight the dragon. Then the next dragon.","Break the world, rebuild it, break it again."],
  lust=["This world is beautiful, and so are the people in it.","Build something romantic. I'll watch.","Endermen are shy. I like shy."],
  gluttony=["Cake in Minecraft is the best. Six slices!","Do villagers cook? Hire one!","Mining makes you hungry. Eat more bread."],
  pride=["This world is mine. Everyone just lives in it.","Build something grand, {player}. Worthy of an audience like me.","The dragon bows to me. Nobody else knows."],
  sloth=["Mining? Hard. Building? Harder. Watching? Best.","The world is big. Staying here is smaller.","Creepers don't bother me. I don't bother them."])
t('friends', ["friend","friends","brother","sister","other gods","the others","family","siblings","do you have friends","are you lonely","lonely","alone"],
  envy=["The others? They all seem to have more. Naturally.","Friends are people who borrow from you.","Lonely? Everyone is, when they look closely."],
  greed=["My siblings owe me. Every one of them.","Friends? Business partners with feelings.","I have lots of wealth. That's company."],
  wrath=["The others are a pain. I love them. Don't tell them.","Friends? I had one. He annoyed me. We're close.","Alone? I make enough noise for company."],
  lust=["My siblings adore me. Obviously.","Alone? Never. Not with you here.","Friends come and go. I prefer lovers who stay."],
  gluttony=["Friends are for sharing food with!","The other gods are good eaters. Except Sloth. Always sleepy.","Lonely? Then bring pizza, and I'll be your friend!"],
  pride=["I have no peers. Only siblings. Some are almost tolerable.","I do not need friends. Admirers are plentiful.","The others? They'd be nothing without me."],
  sloth=["Siblings are a lot of work.","Friends? Mm. Friend. Singular. You. Maybe.","Alone is fine. Quiet. Nice."])
t('fear', ["scared","afraid","fear","terrified","scary","frightened","nervous","spooky","horror","nightmare","monster","creepy","worried"],
  envy=["Fear? I feel it too. I'm afraid you'll leave.","You're scared of me? Lovely. At least I'm noticed.","Fear is just wanting safety. And not having it."],
  greed=["Afraid? Pay me and I'll protect you.","The only thing I fear is poverty.","Scared? Then don't leave my sight. Or my wallet."],
  wrath=["Good. Be scared. Scared people listen.","Fear me or don't. I won't care. Much.","I'm the thing monsters are afraid of."],
  lust=["Don't be scared, darling. I only bite when asked.","I'll hold you. Just for a moment.","Fear makes your pulse so charming."],
  gluttony=["Scared? Eat something. Fear tastes better with gravy.","Monsters aren't scary. I eat them.","Hey, there's no horror cake can't fix."],
  pride=["Quite right to be afraid.","You should tremble. It suits you.","I do not scare. I inspire awe. Terror is a side effect."],
  sloth=["Scared? Mm. Go back to sleep, it's safer.","Monsters are far away. And so is effort.","Nothing scares me. Too tired."])
t('age_home', ["how old","your age","where are you from","where do you live","your home","where do you come from","birthday","when were you born","your house"],
  envy=["Old enough to have counted everything I've ever missed.","I live wherever the grass is greener.","Ageless. Just like my grudges."],
  greed=["I'm as old as the first coin.","I live where the treasure is. Everywhere, in time.","Born rich. Stayed that way."],
  wrath=["Old enough to remember the first fight.","I come from a place no one survives. Quietly.","I was born angry. Happy birthday to me."],
  lust=["A lady never tells. Guess, darling.","I live in the space between desire and regret.","Old as the first kiss, young as the next."],
  gluttony=["As old as the first meal!","I live in the kitchen. Always the kitchen.","Born hungry, and growing every day."],
  pride=["I am as old as honor, and twice as grand.","I live above all else, where I belong.","Age is for mortals. I am timeless."],
  sloth=["Old. So old. I stopped counting.","I live right here. I didn't move.","Mm. Born... sometime. Slowly."])
t('death', ["death","dead","dying","grave","afterlife","soul","souls","die","funeral","ghost","reaper","coffin","skeleton"],
  envy=["Death is the only thing no one can take from you.","The dead have it easy. They don't want anything.","I'll envy your soul when it leaves."],
  greed=["Death? A final, awful bankruptcy.","Souls are the only currency that never inflates.","You can't take it with you. But I'll take it before."],
  wrath=["Death is easy. Living angry is harder.","The dead don't scream. That's unfair.","I've killed a few. It wasn't enough."],
  lust=["Death is the ultimate seduction, and the cruelest.","Don't speak of dying, {player}. Not while you're warm.","Even the dead dream of being touched."],
  gluttony=["Death? Hm. Do they serve food there?","The dead are always hungry. Poor things.","Even ghosts get peckish."],
  pride=["Death bows to me. Naturally.","Mortals die. I endure.","Your death will be properly honored. Mine will never come."],
  sloth=["Death is just a really long nap.","Mm. Sounds restful.","Dying seems tiring. Pass."])
t('advice', ["advice","what should i do","guide me","teach me","wisdom","meaning of life","why","how do i","should i","help me decide","what do you think","opinion","recommend"],
  envy=["Stop comparing. Or compare and win. Pick one.","Want what you have. It's harder than it sounds.","Advice? Don't watch others. I should take that, too."],
  greed=["Spend wisely. Or don't spend at all.","Always charge more than they expect.","The best deal is the one where you win and they thank you."],
  wrath=["Breathe. Then do it. Then hit something.","Do the thing that frightens you. Loudly.","Don't hold it in. Choose where to aim it."],
  lust=["Follow your heart. Then follow it a bit farther.","Never regret something that made you feel alive.","Trust the thing you can't stop thinking about."],
  gluttony=["Eat well. Share generously. Nap after.","Life is short. Dessert first.","The answer is always more soup."],
  pride=["Walk like you're the reason the sun rose.","Believe in yourself. That's the first lesson of greatness.","Never apologize for excelling."],
  sloth=["Do less. Better.","Rest first. The answer will come to you.","Why rush? Everything gets done eventually."])
t('compliment', ["amazing","awesome","cool","great","wonderful","impressive","nice","good","fantastic","perfect","incredible","best","magnificent","epic","powerful god","well done"],
  envy=["Kind words. I'd prefer someone else didn't get any.","You're too generous. Say it to the others less.","Thank you. I'll remember it. Possibly forever."],
  greed=["Flattery? Accepted. Gifts also accepted.","Compliments are lovely. Gold is lovelier.","You have an eye for value."],
  wrath=["Hmph. ...Well. Thank you.","Don't make me blush. It looks like rage.","...Good. Keep that attitude."],
  lust=["Mm, tell me more.","You're sweet. And a little dangerous.","Flatter me again and I may reward you."],
  gluttony=["You're awesome too! Want cake?","Thank you! You're amazing! And snacks! Amazing snacks!","Aww! Warm and fuzzy! Like soup!"],
  pride=["Of course. But thank you for noticing.","Obvious, yet appreciated.","You see clearly. How refreshing."],
  sloth=["Aww. Thanks. Slowly blushing.","Nice. Thank you. Now... naptime.","Good. Mm. Appreciated. Zzz."])
t('bored', ["bored","boring","entertain","entertain me","play","play with me","do something","nothing to do","dull"],
  envy=["Bored? Watch someone else's life. It's more exciting.","Play? With me? I'll just want to win.","Go find what others have. It's a hobby."],
  greed=["Bored? Let's count things.","Play a game? Winner takes all. I'm the winner.","Do something? Sure. Pay me."],
  wrath=["Bored? Let's start a fight. Any fight.","Fun? I'll break something. Come watch.","Wait for the next outburst. It's coming."],
  lust=["Bored? I know a few ways to fix that.","Play with me, {player}. I'll teach you.","Come closer. Let's be entertained together."],
  gluttony=["Bored? Snack time fixes it!","Let's play 'what's for dinner'! It's my favorite!","Bored is just hunger in disguise."],
  pride=["Entertain you? I am the entertainment.","Play? I only play with equals. You may watch.","Bored? Then watch me. Everyone does."],
  sloth=["Bored? Mm. I'm boredom's best friend.","Play... lying down. Okay.","Do something? Tomorrow."])
t('weather', ["rain","sun","moon","night","day","storm","sky","stars","thunder","snow","cold","hot","wind","weather","sunset","sunrise"],
  envy=["The sky is blue and I'm green. Seems unfair.","Everyone else gets the sunsets, I get the watching.","The stars belong to everyone. Greedy things."],
  greed=["I'd buy the sun if it were for sale.","Rain is free. It insults me.","The stars? I'd keep them in a jar."],
  wrath=["Storm? Good. Match my mood.","Thunder is only the sky losing its temper.","Cold? Heat? Don't care. Everything is rage."],
  lust=["A starlit night is made for two.","Rain on skin. Mm. Can you imagine?","Sunsets are the sky's version of a blush."],
  gluttony=["Rain makes soup weather. Soup!","A hot day deserves ice cream. Several.","Snow is just cold sugar. Delicious."],
  pride=["The sky was built to frame me.","Stars? They twinkle for me.","Even storms yield when I walk past."],
  sloth=["Rain is the best lullaby.","The moon is up. Sleep.","Night is the best. Day is... fine."])
t('music', ["sing","song","music","dance","sing for me","play music","melody","concert","singing","dancing"],
  envy=["I'd sing, but someone sings it better.","Dance? With whom? I'll want their partner.","Music is the sound of others being admired."],
  greed=["I'll sing for gold.","A concert? I'll take the ticket sales.","Dancing is expensive. Shoes, venue, hours."],
  wrath=["Sing? I roar. It's close.","Dance of the furious: stomp, slam, repeat.","Music is better when it's loud and violent."],
  lust=["Dance with me, {player}.","I'll hum something that makes you shiver.","Music is just desire made audible."],
  gluttony=["Sing for your supper! I'll hum along!","Dancing burns calories. Which means more dinner!","Music is better with snacks."],
  pride=["I don't sing. I am sung about.","Dance? I accept applause.","The best music is my name, performed properly."],
  sloth=["Sing? Zzz... la. There.","Dance? Standing is hard enough.","A lullaby, please. Nothing faster."])
t('come', ["come here","come closer","summon","morph","become","spawn","appear","follow me","come with me","move","teleport","go away","leave me alone"],
  envy=["Come here? I'd rather be wherever you are not.","Follow you? I always do. Quietly.","Go away? Never. You'd do something interesting without me."],
  greed=["Come with you? What's in it for me?","Moving costs extra. Everything costs extra.","Go away? Pay me to leave."],
  wrath=["Come here? NO. You come here.","Move? I go where the trouble is.","Leave? Make me. Please."],
  lust=["Come closer? You first, darling.","I'll follow you anywhere. Almost.","Go away? You don't mean that."],
  gluttony=["Come with me! There's a buffet!","Follow? Where? Is there food?","Go away? I just got here! And I'm hungry!"],
  pride=["Come to you? Surely you meant the reverse.","I move for no one. But I might consider it.","Leave? When I'm good and ready."],
  sloth=["Come... there? Far. No.","Follow? Ugh. Carry me.","Go away? Gladly. By not moving at all."])
t('size', ["big","small","huge","tiny","tall","giant","short","large","massive","enormous","little"],
  envy=["Big? Someone is always bigger. I notice.","You're small, but you have the things I want.","Size is only impressive if it's mine."],
  greed=["Bigger is better. Especially vaults.","Huge? Naturally. I hold a lot.","Small things carry big prices."],
  wrath=["Big? I get bigger when I'm angry.","Small things sting worst.","Huge problem? I'll handle it."],
  lust=["It's not size, darling. It's attention.","Tall, small... I like variety.","Big or small, you have my interest."],
  gluttony=["I'm big because I'm happy!","Small portions are the real tragedy.","Huge appetite, tiny patience."],
  pride=["I am as large as my greatness demands.","Tall? Every inch is deserved.","Small things should look up to me. They do."],
  sloth=["Big... heavy. Small... lighter. Both tiring.","Huge naps are best.","Tiny effort, big results."])
t('yesno', ["yes","yeah","yep","no","nope","maybe","okay","ok","sure","fine","alright","right","exactly","true","false","really","wow","oh","hmm","huh","what"],
  envy=["Yes? Of course. Everyone gets a yes but me.","Fine. I'll want it later.","Really? That's more than I had."],
  greed=["Yes? Excellent. Sign here.","No? There's always a price that turns it into yes.","Maybe? I accept deposits."],
  wrath=["Good. Don't waste my time.","No? We'll see.","Hmph. Fine."],
  lust=["Yes? How nice. Say it again.","Mm, maybe. I like when you hesitate.","Really? Tell me more."],
  gluttony=["Yes! Yes! More!","No? Then more for me!","Maybe? Maybe means yes!"],
  pride=["Obviously.","Of course. I was right all along.","You are agreeing with the correct party."],
  sloth=["Mm. Yes. ...No. Whatever.","Okay. Zzz.","Hm. Yeah. Eventually."])

# ---- bigger fallback pools
FALL = dict(
 envy=["I envy that you could say that, {player}.","Say it again. Slowly. I want to remember how it sounded.","Others speak more beautifully. Still, I'm listening.","Hmm. That's something I wish I'd said.","You say that like it belongs to you. Hm. Lucky.","I envy your voice. It carries.","Interesting. Does anyone else know?","Please go on. Someone else gets your words otherwise."],
 greed=["That will cost you.","I'll keep that sentence. It might be worth something later.","Say it again. For the record.","Hm. Is there a profit in this conversation?","Intriguing. What's in it for me?","Hold that thought. I want to price it.","Mm. Offer me something and I'll answer better.","Words are cheap. Make me a deal."],
 wrath=["Say that clearly.","Hmph. Continue. Quickly.","That had better be going somewhere.","Don't mumble at me.","Louder. I like the energy.","Interesting. Make it count.","I'm listening. Barely. Impatiently.","Hrmph. Is that all?"],
 lust=["Mm. Keep talking, {player}.","Your voice is a lovely distraction.","Say that again. Closer.","You have my full attention. For now.","I don't mind the words. I love the voice.","Careful. I might start to like this.","Interesting. Continue, darling.","Hm. You were saying?"],
 gluttony=["Hm? Sorry, I was thinking about lunch.","Say that with food!","Mmm. Interesting. Like cake.","That sounded delicious!","What? Oh yes, I'm listening. Chewing, too.","Keep talking, I'm fetching snacks.","Say again? My stomach rumbled over you.","Fascinating! Pass the butter."],
 pride=["Fascinating. Go on. Briefly.","I accept your words as tribute.","Speak clearer. I'm not accustomed to guessing.","Noted. You may continue.","Hmm. You almost said something worthy.","You speak well, for a mortal.","I permit it. Continue.","A bold topic. I admire boldness. In moderation."],
 sloth=["Hm... what?","...mm.","Zzz... oh. Sorry. Say it again.","Slowly, please. I'm still processing yesterday.","Yeah. Maybe. Eventually.","Hrmm. Uh-huh.","I heard. I'll think about it. Tomorrow.","...yawn. Continue, if you must."],
)

HEAD = """# What each god sounds like and how it answers whoever talks to it near it (voice chat).
# Section name (envy, greed, ...) = the god's name. Edit freely, then /god reload.
#
# Which god answers: of the gods within listen-radius of the speaker, the one named in what they
# said ("envy, can you hear me?"), otherwise the nearest one.
# Which line: the FIRST trigger (top to bottom) with a keyword in what you said wins - whole words
# or phrases, ignoring case - and one of its replies is picked at random, never the same one twice
# in a row. If nothing matches, a random "fallback" line is used. {player} becomes the speaker's name.
# Put specific phrases above short common words. Hotbar color: hex like "#9B1B30" or a name like green.
"""

out = {}
for g in G:
    b = base[g]
    orig = b['triggers']
    first = [x for x in T if x[0] in ('who_made','hear_me','can_do','how_are_you','greet_time','joke','secret','want')]
    rest = [x for x in T if x not in first and x[0] != 'yesno']
    last = [x for x in T if x[0] == 'yesno']
    def mk(lst): return [{'keywords': k, 'replies': r[g]} for _, k, r in lst]
    seen = set(); fb = []
    for line in b['fallback'] + FALL[g]:
        if line not in seen: seen.add(line); fb.append(line)
    out[g] = {'name': b['name'], 'name-color': b['name-color'], 'text-color': b['text-color'],
              'show-name': b.get('show-name', True), 'triggers': mk(first) + orig + mk(rest) + mk(last), 'fallback': fb}

with open(dst, 'w') as f:
    f.write(HEAD + '\n')
    yaml.safe_dump(out, f, sort_keys=False, allow_unicode=True, width=1000, default_flow_style=False)
n = sum(len(r) for g in out.values() for tr in g['triggers'] for r in [tr['replies']])
print('triggers/god:', len(out['envy']['triggers']), ' total reply lines:', n, ' fallback/god:', len(out['envy']['fallback']))
