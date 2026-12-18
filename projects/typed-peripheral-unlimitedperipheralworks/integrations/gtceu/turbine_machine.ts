import { ConfigurationAPI } from "@siredvin/typed-peripheral-api/configuration";
import { IPeripheralProvider } from "@siredvin/typed-peripheral-base";

/** GTCEu 7.5.3 (1.20.1) / 7.0.2 (1.21.1) native API, delegated without changing return values. @noSelf **/
export interface TurbineMachine extends ConfigurationAPI<object> {
    hasRotor(): boolean;
    getRotorSpeed(): number;
    getMaxRotorHolderSpeed(): number;
    getTotalEfficiency(): number;
    /** On 7.0.2, nominal output EU/t of the active recipe; zero when inactive. */
    getCurrentProduction(): number;
    getOverclockVoltage(): number;
    getRotorDurabilityPercent(): number;
}

export const turbineMachineProvider = new IPeripheralProvider<TurbineMachine>(
    "gtceu:turbine_machine",
    () => null
);
