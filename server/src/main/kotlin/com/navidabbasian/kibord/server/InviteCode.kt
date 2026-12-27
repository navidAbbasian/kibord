package com.navidabbasian.kibord.server

/** QR version 3-L, byte mode, mask 0. Only called for server-issued room codes. */
internal fun inviteCode(room:String):List<String>{
    require(room.matches(Regex("[A-Z]{6}")))
    val base = if (System.getenv("KIBORD_LOCAL_ARENA") == "true")
        "http://127.0.0.1:" + (System.getenv("PORT")?.toIntOrNull() ?: 18462)
    else "https://play.filamid.ir"
    val text="$base/play/?room=$room"
    val bytes=IntArray(55)
    val bits="0100"+text.length.toString(2).padStart(8,'0')+
        text.map { it.code.toString(2).padStart(8,'0') }.joinToString("")+"0000"
    val data=bits.chunked(8)
    for(i in bytes.indices) bytes[i]=when {
        i<data.size -> data[i].toInt(2)
        (i-data.size)%2==0 -> 236
        else -> 17
    }
    fun multiply(a:Int,b:Int):Int{
        var v=0
        for(i in 7 downTo 0){
            v=(v shl 1) xor (if(v>=128)0x11d else 0)
            if((b shr i) and 1==1)v=v xor a
        }
        return v
    }
    var poly=listOf(1)
    var root=1
    repeat(15){
        poly=List(poly.size+1){i->poly.getOrElse(i){0} xor multiply(poly.getOrElse(i-1){0},root)}
        root=multiply(root,2)
    }
    val buffer=bytes.copyOf(70)
    for(i in bytes.indices){
        val factor=buffer[i]
        for(j in poly.indices)buffer[i+j]=buffer[i+j] xor multiply(poly[j],factor)
    }
    val stream=(bytes+buffer.copyOfRange(55,70)).joinToString(""){it.toString(2).padStart(8,'0')}+"0000000"
    val grid=Array(29){CharArray(29){'?'}}
    fun put(x:Int,y:Int,black:Boolean){
        if(x in 0..28 && y in 0..28)grid[y][x]=if(black)'1' else '0'
    }
    for(i in 0..28){put(i,6,i%2==0);put(6,i,i%2==0)}
    fun square(x:Int,y:Int,r:Int){
        for(i in -r..r)for(j in -r..r){
            val dist=maxOf(kotlin.math.abs(i),kotlin.math.abs(j))
            put(x+i,y+j,if(r==4)dist!=4 && dist!=2 else dist!=1)
        }
    }
    square(3,3,4);square(25,3,4);square(3,25,4);square(22,22,2)
    fun format(i:Int)=((0x77c4 shr i) and 1)==1
    for(i in 0..5)put(8,i,format(i))
    put(8,7,format(6));put(8,8,format(7));put(7,8,format(8))
    for(i in 9..14)put(14-i,8,format(i))
    for(i in 0..7)put(28-i,8,format(i))
    for(i in 8..14)put(8,14+i,format(i))
    put(8,21,true)
    var p=0
    var right=28
    var up=true
    while(right>0){
        if(right==6)right--
        for(row in 0..28){
            val y=if(up)28-row else row
            for(x in right downTo right-1)if(grid[y][x]=='?'){
                put(x,y,(stream[p++]=='1') xor ((x+y)%2==0))
            }
        }
        up=!up
        right-=2
    }
    check(p==stream.length)
    return grid.map { it.concatToString() }
}
