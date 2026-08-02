package simulator.pheromone;

public enum PheromoneType {
    // Evaporation rates are per-tick multiplicative decay, calibrated for a ~60 tick/sec loop (GamePanel's 16ms Timer)

    // Pheromone decays by multiplying each tick: P_n+1 = P_n * (1 - λ)
    // where:
    //     λ = evaporation rate
    //     P_n = concentration at tick n

    // After n ticks: P_n = P_0 * (1 - λ) ^ n

    // Half-life is when
    //    P_n = P_0 / 2
    // => (1 - λ) ^ n = 1 / 2
    // => n = ln(1/2) / ln(1-λ)

    // t = n / 60
    // where:
    //     60 is the number of ticks per seconds

    // The whole diffusion equation is ∂P/∂t = D * ∇^2(P) − λP + S(x,y)
    // where:
    //      P(x,y,t) = pheromone concentration at position (x, y) at time t
    //      S(x,y) = new pheromone deposited by ants

    HOME_TRAIL(0.0004, 100.0, 0.0144),
    LEAF_TRAIL(0.0012, 100.0, 0.0432),
    CRATE_HELP(0.0025, 60.0,  0.0900);

    public final double evaporationRate;
    public final double maxConcentration;
    public final double diffusionRate;

    PheromoneType(double evaporationRate, double maxConcentration, double diffusionRate) {
        this.evaporationRate = evaporationRate;
        this.maxConcentration = maxConcentration;
        this.diffusionRate = diffusionRate;
    }
}