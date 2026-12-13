package com.fountainpdl.monopoly.engine

/**
 * Editable board data. All money is in naira (classic economy x 1,000).
 * Change names, prices, rents or taxes here (or load another JSON with BoardLoader)
 * without touching the rules engine. Indexes follow the order listed, GO first.
 */
object BoardData {
    val NIGERIA: String = """
{
  "name": "Nigeria",
  "spaces": [
    {"type":"corner","name":"GO","kind":"GO"},
    {"type":"street","name":"Ikorodu","group":"BROWN","price":60000,"rents":[2000,10000,30000,90000,160000,250000]},
    {"type":"card","name":"Community Chest","deck":"COMMUNITY"},
    {"type":"street","name":"Badagry","group":"BROWN","price":60000,"rents":[4000,20000,60000,180000,320000,450000]},
    {"type":"tax","name":"Income Tax","amount":200000},
    {"type":"railroad","name":"Lagos-Ibadan Rail","price":200000},
    {"type":"street","name":"Yaba","group":"LIGHT_BLUE","price":100000,"rents":[6000,30000,90000,270000,400000,550000]},
    {"type":"card","name":"Chance","deck":"CHANCE"},
    {"type":"street","name":"Surulere","group":"LIGHT_BLUE","price":100000,"rents":[6000,30000,90000,270000,400000,550000]},
    {"type":"street","name":"Ikeja","group":"LIGHT_BLUE","price":120000,"rents":[8000,40000,100000,300000,450000,600000]},
    {"type":"corner","name":"Jail","kind":"JAIL"},
    {"type":"street","name":"Wuse","group":"PINK","price":140000,"rents":[10000,50000,150000,450000,625000,750000]},
    {"type":"utility","name":"Electricity Company","price":150000},
    {"type":"street","name":"Garki","group":"PINK","price":140000,"rents":[10000,50000,150000,450000,625000,750000]},
    {"type":"street","name":"Maitama","group":"PINK","price":160000,"rents":[12000,60000,180000,500000,700000,900000]},
    {"type":"railroad","name":"Abuja-Kaduna Rail","price":200000},
    {"type":"street","name":"GRA Port Harcourt","group":"ORANGE","price":180000,"rents":[14000,70000,200000,550000,750000,950000]},
    {"type":"card","name":"Community Chest","deck":"COMMUNITY"},
    {"type":"street","name":"Trans Amadi","group":"ORANGE","price":180000,"rents":[14000,70000,200000,550000,750000,950000]},
    {"type":"street","name":"Old GRA","group":"ORANGE","price":200000,"rents":[16000,80000,220000,600000,800000,1000000]},
    {"type":"corner","name":"Free Parking","kind":"FREE_PARKING"},
    {"type":"street","name":"Lekki","group":"RED","price":220000,"rents":[18000,90000,250000,700000,875000,1050000]},
    {"type":"card","name":"Chance","deck":"CHANCE"},
    {"type":"street","name":"Victoria Island","group":"RED","price":220000,"rents":[18000,90000,250000,700000,875000,1050000]},
    {"type":"street","name":"Ikoyi","group":"RED","price":240000,"rents":[20000,100000,300000,750000,925000,1100000]},
    {"type":"railroad","name":"Warri-Itakpe Rail","price":200000},
    {"type":"street","name":"Enugu GRA","group":"YELLOW","price":260000,"rents":[22000,110000,330000,800000,975000,1150000]},
    {"type":"street","name":"Independence Layout","group":"YELLOW","price":260000,"rents":[22000,110000,330000,800000,975000,1150000]},
    {"type":"utility","name":"Water Corporation","price":150000},
    {"type":"street","name":"New Haven","group":"YELLOW","price":280000,"rents":[24000,120000,360000,850000,1025000,1200000]},
    {"type":"corner","name":"Go To Jail","kind":"GO_TO_JAIL"},
    {"type":"street","name":"Abuja Central","group":"GREEN","price":300000,"rents":[26000,130000,390000,900000,1100000,1275000]},
    {"type":"street","name":"Asokoro","group":"GREEN","price":300000,"rents":[26000,130000,390000,900000,1100000,1275000]},
    {"type":"card","name":"Community Chest","deck":"COMMUNITY"},
    {"type":"street","name":"Jabi","group":"GREEN","price":320000,"rents":[28000,150000,450000,1000000,1200000,1400000]},
    {"type":"railroad","name":"Port Harcourt-Aba Rail","price":200000},
    {"type":"card","name":"Chance","deck":"CHANCE"},
    {"type":"street","name":"Banana Island","group":"DARK_BLUE","price":350000,"rents":[35000,175000,500000,1100000,1300000,1500000]},
    {"type":"tax","name":"Luxury Tax","amount":100000},
    {"type":"street","name":"Eko Atlantic","group":"DARK_BLUE","price":400000,"rents":[50000,200000,600000,1400000,1700000,2000000]}
  ]
}
"""
}
