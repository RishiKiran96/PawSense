"""Actual model invocation on real H.264/AAC test fixture, not a puppy efficacy test."""
import subprocess, pathlib, numpy as np, sys
from ai_edge_litert.interpreter import Interpreter
root=pathlib.Path(__file__).resolve().parent.parent
clip=sys.argv[1]
def media(*args):
    return subprocess.check_output(['ffmpeg','-hide_banner','-loglevel','error','-i',clip,*args,'-'])
def run(name, data, shape):
    model=Interpreter(model_path=str(root/'assets'/name),num_threads=2)
    model.allocate_tensors()
    inp=model.get_input_details()[0];out=model.get_output_details()[0]
    assert tuple(data.shape)==tuple(inp['shape'])
    model.set_tensor(inp['index'],data)
    model.invoke(); result=model.get_tensor(out['index'])
    assert tuple(result.shape)==shape and np.isfinite(result).all() and np.linalg.norm(result)>1e-4
    return result
video=np.frombuffer(media('-vf','scale=224:224','-frames:v','1','-f','rawvideo','-pix_fmt','rgb24'),np.uint8)
assert video.size==224*224*3
voice=np.frombuffer(media('-vn','-ac','1','-ar','16000','-f','f32le'),np.float32)
assert voice.size>=15600
v=run('vision.tflite',video.reshape(1,224,224,3).astype(np.float32)/255,(1,1024))
a=run('audio.tflite',voice[:15600],(1,521))
print('PASS: a real H.264/AAC clip produced finite MobileNet and YAMNet features',v.shape,a.shape)
