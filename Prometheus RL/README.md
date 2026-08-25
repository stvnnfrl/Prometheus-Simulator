### Install dependencies
pip install -r requirements.txt

### PPO Implementation
The Proximal Policy Optimization (PPO) algorithm goes as follow. The first step is to collect the predicted trajectory using the current actor and critic network. Both the actor LSTM and the Critic LSTM use the same shared MLP for feature extraction. From that collected observation, compute returns and advantages. Then, update the two neural networks (actor and critic) using the same loss function. Finally, repeat until termination or truncation (max_ticks).

Here are the details of the implementation.
1. Actor/Policy
   The observation ($x_t \in \mathbb{R}^{18}$) is passed through the policy network. The policy uses a MLP feature extractor followed by an LSTM with a hidden size of 64 (where $h_t, c_t \in \mathbb{R}^{64}$), with:
   $$f_t = \sigma(W_f[x_t, h_{t-1}] + b_f)$$
   $$i_t = \sigma(W_i[x_t, h_{t-1}] + b_i)$$
   $$\tilde{c}_t = \tanh(W_c[x_t,h_{t-1}] + b_c)$$
   $$c_t = f_t \odot c_{t-1} + i_t \odot \tilde{c}_t$$
   $$o_t = \sigma(W_o[x_t, h_{t-1}] + b_o)$$
   $$h_t = o_t \odot \tanh(c_t)$$

   The LSTM output is then passed to an actor head that produces logits for the 10 discrete actions. The agent samples an action from the probability distribution obtained by applying softmax to these logits.

2. Value function  
   The discounted return (for a single trajectory from a state $s_t$) is given by
   $$
   R_t = \sum_{k=0}^{\infty} \gamma^k r_{t+k}
   $$

   A separate network estimates how good the current state is (with gamma = 0.99):
   $$
   V_\phi(s_t) \approx \mathbb{E}[R_t|s_t]
   $$ 

3. Generalized Advantage Estimation (GAE)  
   This calculate value ($A_t$) measures how much better (or worse) the action $a_t$ performed compared with the expected value ($V(s_t)$) of state $s_t$.

   First, calculate the temporal difference (TD) error
   $$
   \delta_t = r_t + \gamma V(s_{t+1}) - V(s_t)
   $$
   where $r_t$ = reward right now.

   Then, use that value to get the GAE (lambda = 0.95):
   $$
   \begin{aligned}
      \hat{A}_t &= \delta_t + \gamma\lambda\delta_{t+1} + (\gamma \lambda )^2\delta_{t+2} + \cdots \\
   &= \sum_{k=0}^{\infty}(\gamma\lambda)^k\delta_{t+k}
   \end{aligned}
   $$
   
4. PPO objective  
   PPO compares the new policy to the old policy:
   $$
   r_t(\theta) = \frac{\pi_{\theta}(a_t|s_t)}{\pi_{\theta_{\text{old}}}(a_t|s_t)}
   $$

   This $r_t$ doesn't mean reward like above. $r_t(\theta)$ simply represents a ratio.

   Then, compute the "CLIP" loss with:
   $$
   L^{CLIP}(\theta) = \mathbb{E}[\text{min}(r_t(\theta)\hat{A}_t, \text{clip}(r_t(\theta), 1-\epsilon, 1+\epsilon)\hat{A}_t)]
   $$

5. Entropy bonus
   Adding this bonus with ent_coef = 0.01 encourages exploration.

   Entropy is given by
   $$
   H(\pi) = -\sum_{a} \pi(a|s) \log \pi(a|s)


6. PPO total loss
   Both actor and critic are optimized through the combined loss
   $$
   L_{\text{total}} = L_{\text{policy}} + c_v L_{\text{value}} - c_eH
   $$
   
   where
   $$
   L_{\text{value}} = \frac{1}{2}(V_\phi(s_t)-R_t)^2
   $$
   and $c_v = 0.5$ (RecurrentPPO's default vf_coef value)

7. Rollout
   n_steps=256 means that the PPO collects 256 timesteps per environment slot before updating the models. For 8 scences and 4 ants, there are 32 environment slots. So one rollout contains roughly 256 x 32 = 8192 agent steps. The PPO updates with a batch_size=256 and n_epochs=10.
