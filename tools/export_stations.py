"""Compile Blockbench cubes into local block models and matching voxel shapes."""
import json
from pathlib import Path
from itertools import product
ROOT=Path(__file__).resolve().parents[1]
assets=ROOT/'src/main/resources/assets/cofire'
def save(path,data):
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8')
def clip(cube,offset):
    lo,hi=cube['from'],cube['to']
    a=[max(x,u) for x,u in zip(lo,offset)]
    b=[min(x,u+16) for x,u in zip(hi,offset)]
    if any(x>=y for x,y in zip(a,b)):return None
    faces={}
    # Minecraft's U is reversed on north/east. V is vertical on side faces.
    for face,(axis,sign,h,v) in {'north':(2,-1,-1,-2),'south':(2,1,1,-2),'east':(0,1,-3,-2),
            'west':(0,-1,3,-2),'up':(1,1,1,3),'down':(1,-1,1,-3)}.items():
        if (a[axis]!=lo[axis] if sign<0 else b[axis]!=hi[axis]):continue
        uv=cube['faces'][face]['uv'][:]
        for i,d in enumerate((h,v)):
            j=abs(d)-1
            scale=(uv[i+2]-uv[i])/(hi[j]-lo[j])
            left,right=a[j]-lo[j],hi[j]-b[j]
            if d<0:left,right=right,left
            uv[i]+=left*scale
            uv[i+2]-=right*scale
        faces[face]=dict(uv=[round(x,4) for x in uv],texture=cube['faces'][face]['texture'])
    return {'from':[x-u for x,u in zip(a,offset)],'to':[x-u for x,u in zip(b,offset)],'faces':faces}
def read_model(name, lift=0):
    import base64
    file=json.loads((ROOT/'models'/(name+'.bbmodel')).read_text('utf8'))
    texture,=file['textures']
    (assets/f'textures/block/{name}_craft.png').write_bytes(base64.b64decode(texture['source'].split(',')[1]))
    tex={'0':f'cofire:block/{name}_craft','particle':'cofire:block/still_iron'}
    elements=[]
    for cube in file['elements']:
        assert not any(cube.get('rotation',[]))
        el={k:cube[k] for k in ('from','to')}
        if cube['name'].startswith('lid_'):
            for k in ('from','to'):el[k][1]+=lift
        el['faces']={side:dict(texture='#0',uv=[x/16 for x in face['uv']]) for side,face in cube['faces'].items()}
        elements.append(el)
    return tex,elements

for station in ('forge_bench','proof_stand','script_desk'):
    tex,elements=read_model(station)
    target='script_desk_base' if station=='script_desk' else station
    save(assets/f'models/block/{target}.json',dict(parent='minecraft:block/block',textures=tex,elements=elements))

def compile_model(name,source,big,opened):
    wine=source=='berry_still'
    width,depth,height=(3,1,2) if wine else (3,3,3) if big else (1,1,2)
    tex,elements=read_model(name,(6 if big else 4) if opened else 0)
    for el in elements:
        assert all(0<=a<b<=16*d for a,b,d in zip(el['from'],el['to'],(width,height,depth))),el
    scale=0.32 if width==3 else 0.45
    if not opened:
        for el in elements:
            for key in ['from','to']:
                el[key]=[(v-8*d)*scale+8 for v,d in zip(el[key],[width,height,depth])]
        save(assets/f'models/item/{name}.json',dict(parent='minecraft:block/block',textures=tex,elements=[{k:e[k] for k in ('from','to','faces')} for e in elements]))
        save(assets/f'items/{name}.json',dict(model=dict(type='minecraft:model',model='cofire:item/'+name)))
        for el in elements:
            for key in ['from','to']:
                el[key]=[round((v-8)/scale+8*d,4) for v,d in zip(el[key],[width,height,depth])]
    groups=[]
    for i,(y,z,x) in enumerate(product(range(height),range(depth),range(width))):
        if wine:
            x=(1,2,1,2,0,0)[i]
            y=(0,0,1,1,0,1)[i]
        elif big and i in (0,4):
            x=z=1 if i==0 else 0
        # Anchor above the heat source. Fold the feet into the lowest part,
        # keeping old top IDs empty for existing worlds and dismantling.
        parts=[]
        if y < height-1:
            for layer in ([0,1] if y==0 else [y+1]):
                for el in elements:
                    c=clip(el,(16*x,16*layer,16*z))
                    if c is None:continue
                    if layer==0:
                        for key in ('from','to'):c[key][1]-=16
                    parts.append(c)
            assert parts,(name,i)
        suffix=f'{name}_{i}'+('_open' if opened else '')
        save(assets/f'models/block/{suffix}.json',dict(parent='minecraft:block/block',textures=tex,elements=parts))
        groups.append([e['from']+e['to'] for e in parts])
        if wine:
            for turn,side in enumerate(['east','south','west','north']):
                variants[f'facing={side},part={i}']=dict(model='cofire:block/'+suffix,y=turn*90)
        else:variants[f'open={str(opened).lower()},part={i}']=dict(model='cofire:block/'+suffix)
    return groups
java="""package com.iafenvoy.cofire.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// Generated from Blockbench and block models by tools/export_stations.py.
public final class StillShapes {
    private static VoxelShape shape(int turns,double[][] boxes){
        VoxelShape result=Shapes.empty();
        for(var b:boxes){
            double x=b[0],z=b[2],u=b[3],w=b[5];
            for(int i=0;i<turns;i++){
                double oldX=x,oldU=u;
                x=16-w;u=16-z;z=oldX;w=oldU;
            }
            result=Shapes.or(result,Block.box(x,b[1],z,u,b[4],w));
        }
        return result.optimize();
    }
    private static VoxelShape[][] build(int count,double[][][] groups){
        var out=new VoxelShape[count][groups.length];
        for(int n=0;n<count;n++)for(int i=0;i<groups.length;i++)out[n][i]=shape(n,groups[i]);
        return out;
    }
"""
for name,source,big in [('berry_still','berry_still',False),('great_still','berry_still',True),('lotus_furnace','lotus_furnace',False),('great_furnace','lotus_furnace',True)]:
    variants={}
    wine=source=='berry_still'
    for opened in ([False] if wine else [False,True]):
        groups=compile_model(name,source,big,opened)
        key=name.upper()+('_OPEN' if opened else '')
        java+=f'    private static final VoxelShape[][] {key}=build({4 if wine else 1},new double[][][]{{\n'
        for group in groups:
            java+='        '+json.dumps(group).replace('[','{').replace(']','}')+',\n'
        java+='    });\n'
    save(assets/f'blockstates/{name}.json',dict(variants=variants))
# Static furniture shares the same cached box union as the cut furnace parts.
for model in ('forge_bench','proof_stand','wide_rack_0_0','rain_lamp_cold','desk_wing',
              'script_desk_base','script_desk_paper','script_desk_pen','desk_roll','desk_stylus'):
    elements=json.loads((assets/f'models/block/{model}.json').read_text('utf8'))['elements']
    assert all('rotation' not in e for e in elements),model
    boxes=[e['from']+e['to'] for e in elements]
    key=model.upper().removesuffix('_0_0').removesuffix('_COLD')
    access='private' if model.startswith(('script_desk_', 'desk_')) and model!='desk_wing' else 'public'
    java+=f'    {access} static final VoxelShape {key} = shape(0, new double[][]{{\n'
    for box in boxes:
        java+='        {'+', '.join(map(str,box))+'},\n'
    java+='    });\n'
java+="""
    private static VoxelShape[] deskStates(VoxelShape base, VoxelShape paper, VoxelShape pen) {
        return new VoxelShape[]{base, Shapes.or(base, paper), Shapes.or(base, pen), Shapes.or(base, paper, pen)};
    }
    private static final VoxelShape[] SMALL = deskStates(SCRIPT_DESK_BASE, SCRIPT_DESK_PAPER, SCRIPT_DESK_PEN);
    private static final VoxelShape[] WIDE = deskStates(DESK_WING, DESK_ROLL, DESK_STYLUS);

    public static VoxelShape desk(boolean wide, boolean paper, boolean pen) {
        return (wide ? WIDE : SMALL)[(paper ? 1 : 0) | (pen ? 2 : 0)];
    }
"""
java+="""
    static VoxelShape get(boolean big,int part,Direction direction){
        int turns=switch(direction){case SOUTH->1;case WEST->2;case NORTH->3;default->0;};
        return (big?GREAT_STILL:BERRY_STILL)[turns][part];
    }
    static VoxelShape furnace(boolean big,boolean open,int part){
        return (big?(open?GREAT_FURNACE_OPEN:GREAT_FURNACE):(open?LOTUS_FURNACE_OPEN:LOTUS_FURNACE))[0][part];
    }
}
"""
(ROOT/'src/main/java/com/iafenvoy/cofire/block/StillShapes.java').write_text(java,'utf8')
